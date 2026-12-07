package client;

import com.google.gson.Gson;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;

public class WebSocketFacade extends Endpoint {
    private Session session;
    private final ServerMessageObserver observer;
    private final Gson gson = new Gson();

    public WebSocketFacade(String serverUrl, ServerMessageObserver observer) {
        this.observer = observer;
    }

    @Override
    public void onOpen(Session session, EndpointConfig config) {
        // required by Endpoint; nothing will be done here
    }
}