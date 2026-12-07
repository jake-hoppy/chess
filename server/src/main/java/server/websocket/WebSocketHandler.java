package server.websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPosition;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.AuthDAO;
import dataaccess.DataAccessException;
import dataaccess.GameDAO;
import io.javalin.websocket.*;
import model.AuthData;
import model.GameData;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.MakeMoveCommand;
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
                sendError(session, "Error: unauthorized");
                return;
            }
            if (command.getGameID() == null) {
                sendError(session, "Error: missing game ID");
                return;
            }
            GameData game = gameDAO.getGame(command.getGameID());
            if (game == null) {
                sendError(session, "Error: game not found");
                return;
            }

            String username = auth.username();
            switch (command.getCommandType()) {
                case CONNECT -> connect(session, username, game);
                case MAKE_MOVE -> {
                    MakeMoveCommand moveCommand = gson.fromJson(ctx.message(), MakeMoveCommand.class);
                    makeMove(session, username, game, moveCommand.getMove());
                }
                case RESIGN -> resign(session, username, game);
                case LEAVE -> leave(session, username, game);
            }

        } catch (Exception e) {
            sendError(session, "Error: " + e.getMessage());
        }
    }

    private void connect(Session session, String username, GameData game) {
        connections.add(game.gameID(), session);
        connections.send(session, new LoadGameMessage(game.game()));

        ChessGame.TeamColor color = playerColor(username, game);
        String role;
        if (color == ChessGame.TeamColor.WHITE) {
            role = "the white player";
        } else if (color == ChessGame.TeamColor.BLACK) {
            role = "the black player";
        } else {
            role = "an observer";
        }
        connections.broadcast(game.gameID(), session,
                new NotificationMessage(username + " joined the game as " + role));
    }

    private void makeMove(Session session, String username, GameData game, ChessMove move)
            throws DataAccessException {
        ChessGame chess = game.game();

        if (chess.isGameOver()) {
            sendError(session, "Error: the game is over");
            return;
        }
        ChessGame.TeamColor color = playerColor(username, game);
        if (color == null) {
            sendError(session, "Error: observers can't make moves");
            return;
        }
        if (chess.getTeamTurn() != color) {
            sendError(session, "Error: it's not your turn");
            return;
        }

        try {
            chess.makeMove(move);
        } catch (InvalidMoveException e) {
            sendError(session, "Error: illegal move");
            return;
        }

        ChessGame.TeamColor opponent =
                (color == ChessGame.TeamColor.WHITE) ? ChessGame.TeamColor.BLACK : ChessGame.TeamColor.WHITE;
        String opponentName =
                (opponent == ChessGame.TeamColor.WHITE) ? game.whiteUsername() : game.blackUsername();

        String status = null;
        if (chess.isInCheckmate(opponent)) {
            status = opponentName + " is in checkmate. " + username + " wins!";
            chess.setGameOver(true);
        } else if (chess.isInStalemate(opponent)) {
            status = "Stalemate! The game is a draw.";
            chess.setGameOver(true);
        } else if (chess.isInCheck(opponent)) {
            status = opponentName + " is in check.";
        }

        gameDAO.updateGame(game);

        connections.broadcast(game.gameID(), null, new LoadGameMessage(chess));
        connections.broadcast(game.gameID(), session,
                new NotificationMessage(username + " moved " + describe(move)));
        if (status != null) {
            connections.broadcast(game.gameID(), null, new NotificationMessage(status));
        }
    }

    private void resign(Session session, String username, GameData game) throws DataAccessException {
        ChessGame chess = game.game();

        if (playerColor(username, game) == null) {
            sendError(session, "Error: observers can't resign");
            return;
        }
        if (chess.isGameOver()) {
            sendError(session, "Error: the game is already over");
            return;
        }

        chess.setGameOver(true);
        gameDAO.updateGame(game);

        connections.broadcast(game.gameID(), null,
                new NotificationMessage(username + " resigned. The game is over."));
    }

    private void leave(Session session, String username, GameData game) throws DataAccessException {
        ChessGame.TeamColor color = playerColor(username, game);

        if (color == ChessGame.TeamColor.WHITE) {
            gameDAO.updateGame(new GameData(game.gameID(), null, game.blackUsername(),
                    game.gameName(), game.game()));
        } else if (color == ChessGame.TeamColor.BLACK) {
            gameDAO.updateGame(new GameData(game.gameID(), game.whiteUsername(), null,
                    game.gameName(), game.game()));
        }

        connections.remove(game.gameID(), session);
        connections.broadcast(game.gameID(), session,
                new NotificationMessage(username + " left the game"));
    }

    private ChessGame.TeamColor playerColor(String username, GameData game) {
        if (username.equals(game.whiteUsername())) {
            return ChessGame.TeamColor.WHITE;
        }
        if (username.equals(game.blackUsername())) {
            return ChessGame.TeamColor.BLACK;
        }
        return null;
    }

    private String describe(ChessMove move) {
        return square(move.getStartPosition()) + " to " + square(move.getEndPosition());
    }

    private String square(ChessPosition pos) {
        return "" + (char) ('a' + pos.getColumn() - 1) + pos.getRow();
    }

    private void sendError(Session session, String message) {
        connections.send(session, new ErrorMessage(message));
    }
}