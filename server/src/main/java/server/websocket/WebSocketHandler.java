package server.websocket;

import com.google.gson.Gson;
import dataaccess.AuthDAO;
import dataaccess.GameDAO;
import io.javalin.websocket.*;
import model.AuthData;
import model.GameData;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;

public class WebSocketHandler implements WsConnectHandler, WsCloseHandler, WsMessageHandler {
    private final AuthDAO authDAO;
    private final GameDAO gameDAO;
    private final ConnectionManager connections = new ConnectionManager();
    private final Gson gson = new Gson();

    public WebSocketHandler(AuthDAO authDAO, GameDAO gameDAO) {
        this.authDAO = authDAO;
        this.gameDAO = gameDAO;
    }

    @Override
    public void handleConnect(WsConnectContext ctx) {
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        connections.removeEverywhere(ctx.session);
    }

    @Override
    public void handleMessage(WsMessageContext ctx) {
        Session session = ctx.session;
        try {
            UserGameCommand command = gson.fromJson(ctx.message(), UserGameCommand.class);

            AuthData auth = authDAO.getAuth(command.getAuthToken());
            if (auth == null) {
                connections.send(session, new ErrorMessage("Error: unauthorized"));
                return;
            }
            if (command.getGameID() == null) {
                connections.send(session, new ErrorMessage("Error: missing game ID"));
                return;
            }
            GameData game = gameDAO.getGame(command.getGameID());
            if (game == null) {
                connections.send(session, new ErrorMessage("Error: game not found"));
                return;
            }
            switch (command.getCommandType()) {
                case CONNECT -> connect(session, auth.username(), game);
                case MAKE_MOVE, LEAVE, RESIGN ->
                        connections.send(session, new ErrorMessage("Error: not implemented yet"));
            }

        } catch (Exception e) {
            connections.send(session, new ErrorMessage("Error: invalid command"));
        }
    }
    private void connect(Session session, String username, GameData game) {
        connections.add(game.gameID(), session);
        connections.send(session, new LoadGameMessage(game.game()));

        String role;
        if (username.equals(game.whiteUsername())) {
            role = "the white player";
        } else if (username.equals(game.blackUsername())) {
            role = "the black player";
        } else {
            role = "an observer";
        }
        connections.broadcast(game.gameID(), session,
                new NotificationMessage(username + " joined the game as " + role));
    }
}