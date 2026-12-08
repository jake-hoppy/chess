package ui;

import chess.ChessGame;
import client.ResponseException;
import client.ServerMessageObserver;
import client.WebSocketFacade;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import java.util.Collection;
import java.util.HashSet;

import java.util.Locale;

import static ui.EscapeSequences.*;

public class GameplayClient implements ServerMessageObserver {

    private final WebSocketFacade ws;
    private final String authToken;
    private final int gameID;
    private final ChessGame.TeamColor color;   // null means observer
    private volatile ChessGame game;           // latest board from the server
    private boolean left = false;
    private boolean confirmingResign = false;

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

    public String eval(String input) {
        String[] tokens = input.trim().split("\\s+");
        String cmd = tokens[0].toLowerCase();

        if (confirmingResign) {
            confirmingResign = false;
            if (cmd.equals("yes") || cmd.equals("y")) {
                return resignConfirmed();
            }
            return "Resign cancelled.\n";
        }

        return switch (cmd) {
            case "redraw" -> redraw();
            case "leave" -> leave();
            case "move" -> move(tokens);
            case "resign" -> resign();
            case "highlight" -> highlight(tokens);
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
    private String move(String[] tokens) {
        if (color == null) {
            return "Observers can't make moves.\n";
        }
        if (tokens.length < 3 || tokens.length > 4) {
            return "Usage: move <FROM> <TO> [q|r|b|n]   (e.g. move e2 e4)\n";
        }
        ChessPosition from = parseSquare(tokens[1]);
        ChessPosition to = parseSquare(tokens[2]);
        if (from == null || to == null) {
            return "Squares look like e2 or h8 (letters a-h, numbers 1-8).\n";
        }

        ChessPiece.PieceType promotion = null;
        if (tokens.length == 4) {
            promotion = parsePromotion(tokens[3]);
            if (promotion == null) {
                return "Promotion piece must be q, r, b, or n.\n";
            }
        } else if (needsPromotion(from, to)) {
            return "Pawn promotion! Pick a piece, e.g.: move " + tokens[1] + " " + tokens[2]
                    + " q   (q, r, b, or n)\n";
        }

        try {
            ws.makeMove(authToken, gameID, new ChessMove(from, to, promotion));
        } catch (ResponseException e) {
            return e.getMessage() + "\n";
        }
        return "";
    }

    private ChessPosition parseSquare(String text) {
        if (text.length() != 2) {
            return null;
        }
        char file = Character.toLowerCase(text.charAt(0));
        char rank = text.charAt(1);
        if (file < 'a' || file > 'h' || rank < '1' || rank > '8') {
            return null;
        }
        return new ChessPosition(rank - '0', file - 'a' + 1);
    }

    private ChessPiece.PieceType parsePromotion(String text) {
        return switch (text.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> null;
        };
    }

    private boolean needsPromotion(ChessPosition from, ChessPosition to) {
        if (game == null) {
            return false;
        }
        ChessPiece piece = game.getBoard().getPiece(from);
        return piece != null
                && piece.getPieceType() == ChessPiece.PieceType.PAWN
                && (to.getRow() == 8 || to.getRow() == 1);
    }
    private String resign() {
        if (color == null){
            return "Observers can't resign. \n";
        }
        confirmingResign = true;
        return "Are you sure you want to resign? (Yes/No)\n";
    }

    private String resignConfirmed() {
        try{
            ws.resign(authToken, gameID);
        } catch (ResponseException e) {
            return e.getMessage() + "\n";
        }
        return "";
    }
    private String highlight(String[] tokens) {
        if (tokens.length != 2) {
            return "Usage: highlight <SQUARE>   (e.g. highlight e2)\n";
        }
        if (game == null) {
            return "The board hasn't loaded yet.\n";
        }
        ChessPosition square = parseSquare(tokens[1]);
        if (square == null) {
            return "Squares look like e2 or h8 (letters a-h, numbers 1-8).\n";
        }
        if (game.getBoard().getPiece(square) == null) {
            return "There's no piece on " + tokens[1] + ".\n";
        }

        Collection<ChessPosition> targets = new HashSet<>();
        for (ChessMove move : game.validMoves(square)) {
            targets.add(move.getEndPosition());
        }
        return BoardPrinter.draw(game.getBoard(), perspective(), square, targets);
    }
}