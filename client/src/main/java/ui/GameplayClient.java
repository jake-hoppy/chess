package ui;

import chess.ChessGame;
import client.ResponseException;
import client.ServerMessageObserver;
import client.WebSocketFacade;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.Locale;

import static ui.EscapeSequences.*;

public class GameplayClient implements ServerMessageObserver {

    private final WebSocketFacade ws;
    private final String authToken;
    private final int gameID;
    private final ChessGame.TeamColor color;   // null means observer
    private volatile ChessGame game;           // latest board from the server
    private boolean left = false;

    public GameplayClient(String serverUrl, String authToken, int gameID,
                          ChessGame.TeamColor color) throws ResponseException {
        this.authToken = authToken;
        this.gameID = gameID;
        this.color = color;
        this.ws = new WebSocketFacade(serverUrl, this);
        ws.connect(authToken, gameID);
    }

    @Override
    public void notify(ServerMessage message) {
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                game = ((LoadGameMessage) message).getGame();
                System.out.print("\n" + drawBoard());
            }
            case NOTIFICATION -> System.out.print("\n" + SET_TEXT_COLOR_GREEN
                    + ((NotificationMessage) message).getMessage() + RESET_TEXT_COLOR + "\n");
            case ERROR -> System.out.print("\n" + SET_TEXT_COLOR_RED
                    + ((ErrorMessage) message).getErrorMessage() + RESET_TEXT_COLOR + "\n");
        }
        System.out.print("[IN GAME] >>> ");
    }

    private ChessGame.TeamColor perspective() {
        return (color == null) ? ChessGame.TeamColor.WHITE : color;
    }

    private String drawBoard() {
        return BoardPrinter.draw(game.getBoard(), perspective());
    }

    public boolean hasLeft(){
        return left;
    }

    public String eval(String input){
        String[] tokens = input.trim().split("\\s+");
        String cmd = tokens[0].toLowerCase();
        return switch (cmd) {
            case "redraw" -> redraw();
            case "leave" -> leave();
            default -> help();
        };
    }
    public String help() {
        String common = """
                  redraw: redraw the chess board
                  highlight <SQUARE>: show legal moves for a piece (e.g. highlight e2)
                  leave: leave the game
                  help: show possible commands
                """;
        if (color == null) {
            return common;
        }
        return """
                  move <FROM> <TO> [PROMOTION] - make a move (e.g. move e2 e4, move e7 e8 q)
                  resign - forfeit the game
                """ + common;
    }

    private String redraw(){
        if (game == null){
            return "The board hasn't loaded yet.\n";
        }
        return drawBoard();
    }
    private String leave() {
        try {
            ws.leave(authToken,gameID);
        } catch (ResponseException e){
            //leaving anyway
        }
        left = true;
        return "you left the game. \n";
    }
}