package client;

import com.google.gson.Gson;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
import jakarta.websocket.WebSocketContainer;
import jakarta.websocket.MessageHandler;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;
import chess.ChessMove;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import java.io.IOException;

import java.net.URI;

public class WebSocketFacade extends Endpoint {
    private Session session;
    private final ServerMessageObserver observer;
    private final Gson gson = new Gson();

    public WebSocketFacade(String serverUrl, ServerMessageObserver observer) throws ResponseException {
        this.observer = observer;
        try {
            URI uri = new URI(serverUrl.replace("http", "ws") + "/ws");
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, uri);
            this.session.addMessageHandler(new MessageHandler.Whole<String>() {
                @Override
                public void onMessage(String text) {
                    handleMessage(text);
                }
            });
        } catch (Exception e) {
            throw new ResponseException(0, "Couldn't connect to the game server.");
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig config) {
        // required by Endpoint; nothing to do here
    }
    private void handleMessage(String text) {
        try {
            ServerMessage base = gson.fromJson(text, ServerMessage.class);
            ServerMessage message = switch (base.getServerMessageType()) {
                case LOAD_GAME -> gson.fromJson(text, LoadGameMessage.class);
                case ERROR -> gson.fromJson(text, ErrorMessage.class);
                case NOTIFICATION -> gson.fromJson(text, NotificationMessage.class);
            };
            observer.notify(message);
        } catch (Throwable t) {
            System.out.println("Problem reading a message from the server.");
        }
    }

    public void connect(String authToken, int gameID) throws ResponseException {
        send(new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameID));
    }

    public void makeMove(String authToken, int gameID, ChessMove move) throws ResponseException {
        send(new MakeMoveCommand(authToken, gameID, move));
    }

    public void resign(String authToken, int gameID) throws ResponseException {
        send(new UserGameCommand(UserGameCommand.CommandType.RESIGN, authToken, gameID));
    }

    public void leave(String authToken, int gameID) throws ResponseException {
        send(new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameID));
        try {
            session.close();
        } catch (IOException ignored) {
        }
    }

    private void send(UserGameCommand command) throws ResponseException {
        try {
            session.getBasicRemote().sendText(gson.toJson(command));
        } catch (IOException e) {
            throw new ResponseException(0, "Lost connection to the game server.");
        }
    }
}