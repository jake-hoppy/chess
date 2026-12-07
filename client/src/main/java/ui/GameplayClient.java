package ui;

import client.ServerMessageObserver;
import websocket.messages.ServerMessage;
import chess.ChessGame;
import client.ResponseException;
import client.WebSocketFacade;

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
        // filled in later
    }
}