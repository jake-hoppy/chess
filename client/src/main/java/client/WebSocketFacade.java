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
}