package ui;

import client.ServerFacade;
import java.util.Scanner;

public class Repl {
    private final ServerFacade facade;
    private final PreloginClient prelogin;
    private PostloginClient postlogin;   // null while logged out
    private GameplayClient gameplay;     // null while not in a game

    public Repl(ServerFacade facade) {
        this.facade = facade;
        this.prelogin = new PreloginClient(facade);
    }

    public void run() {
        System.out.println("♕ Welcome to 240 Chess. Type help to get started.");
        Scanner scanner = new Scanner(System.in);

        while (true) {
            String prompt;
            if (gameplay != null) {
                prompt = "[IN GAME]";
            } else if (postlogin != null) {
                prompt = "[" + postlogin.username() + "]";
            } else {
                prompt = "[LOGGED_OUT]";
            }
            System.out.print("\n" + prompt + " >>> ");
            if (!scanner.hasNextLine()) {
                break;   // Ctrl-D: exit cleanly instead of crashing
            }
            String line = scanner.nextLine();

            if (gameplay != null) {
                System.out.print(gameplay.eval(line));
                if (gameplay.hasLeft()) {
                    gameplay = null;
                    System.out.print(postlogin.help());
                }
            } else if (postlogin == null) {
                String result = prelogin.eval(line);
                if (result.equals("quit")) {
                    break;
                }
                System.out.print(result);
                if (prelogin.authToken() != null) {
                    postlogin = new PostloginClient(facade, prelogin.authToken(), prelogin.username());
                    prelogin.reset();
                    System.out.print(postlogin.help());
                }
            } else {
                System.out.print(postlogin.eval(line));
                if (postlogin.isLoggedOut()) {
                    postlogin = null;
                } else {
                    gameplay = postlogin.takeGameplay();
                }
            }
        }
        System.out.println("Goodbye!");
    }
}