package chess;

import model.GameData;

import java.util.Collection;
import java.util.ArrayList;
import java.util.Objects;

/**
 * A class that can manage a chess game, making moves on a board
 * <p>
 * Note: You can add to this class, but you may not alter
 * signature of the existing methods.
 */
public class ChessGame {
    private ChessBoard board;
    private TeamColor teamTurn;
    private boolean gameOver = false;

    public ChessGame() {
        this.board = new ChessBoard();
        board.resetBoard();
        this.teamTurn = TeamColor.WHITE;
    }

    public TeamColor getTeamTurn() {
        return teamTurn;
    }

    public void setTeamTurn(TeamColor team) {
        teamTurn = team;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }

    /**
     * Enum identifying the 2 possible teams in a chess game
     */
    public enum TeamColor {
        WHITE,
        BLACK
    }

    public Collection<ChessMove> validMoves(ChessPosition startPosition) {
        ChessPiece starting = board.getPiece(startPosition);
        if (starting == null){
            return null;
        }
        Collection<ChessMove> moves = starting.pieceMoves(board, startPosition);
        ArrayList<ChessMove> legalMoves = new ArrayList<>();
        for (ChessMove move:moves){
            ChessBoard copy = new ChessBoard(board);
            ChessPosition start = move.getStartPosition();
            ChessPosition end = move.getEndPosition();
            copy.addPiece(end, board.getPiece(start));
            copy.addPiece(start, null);
            if (isInCheckOnBoard(starting.getTeamColor(),copy) == false){
                legalMoves.add(move);
            }
        }
        return legalMoves;
    }

    public void makeMove(ChessMove move) throws InvalidMoveException {
        ChessPosition start = move.getStartPosition();
        ChessPiece piece = board.getPiece(start);
        if (piece == null){
            throw new InvalidMoveException("No piece at starting position");
        }
        if (piece.getTeamColor() != teamTurn){
            throw new InvalidMoveException("Not your turn!");
        }
        if (!validMoves(start).contains(move)){
            throw new InvalidMoveException("Illegal move");
        }
        ChessPosition end = move.getEndPosition();
        if (move.getPromotionPiece() != null) {
            board.addPiece(end, new ChessPiece(piece.getTeamColor(), move.getPromotionPiece()));
        } else {
            board.addPiece(end, piece);
        }
        board.addPiece(start, null);
        if (teamTurn == TeamColor.BLACK){
            teamTurn = TeamColor.WHITE;
        } else {
            teamTurn = TeamColor.BLACK;
        }
    }
    private boolean hasAnyValidMoves (TeamColor teamColor){
        for (int i=1; i<=8; i++){
            for (int j=1; j<=8; j++){
                ChessPosition square = new ChessPosition(i,j);
                ChessPiece piece = board.getPiece(square);
                if(piece != null && piece.getTeamColor() == teamColor && !validMoves(square).isEmpty()){
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isInCheck(TeamColor teamColor) {
        return isInCheckOnBoard(teamColor, board);
    }

    private ChessPosition findKing(TeamColor teamColor, ChessBoard board) {
        for (int i=1; i<=8; i++){
            for (int j=1; j<=8; j++){
                ChessPosition square = new ChessPosition(i,j);
                ChessPiece piece = board.getPiece(square);
                if(piece != null && ChessPiece.PieceType.KING == piece.getPieceType() && piece.getTeamColor() == teamColor){
                    return square;
                }
            }
        }
        return null;
    }
    private boolean isInCheckOnBoard(TeamColor teamColor, ChessBoard board){
        ChessPosition kingPosition = findKing(teamColor,board);
        for (int i=1; i<=8; i++){
            for (int j=1; j<=8; j++){
                ChessPosition square = new ChessPosition(i,j);
                ChessPiece piece = board.getPiece(square);
                if (piece != null && piece.getTeamColor() != teamColor
                        && canAttack(piece, board, square, kingPosition)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canAttack(ChessPiece piece, ChessBoard board, ChessPosition from, ChessPosition target) {
        for (ChessMove move : piece.pieceMoves(board, from)) {
            if (move.getEndPosition().equals(target)) {
                return true;
            }
        }
        return false;
    }
    /**
     * Determines if the given team is in checkmate
     *
     * @param teamColor which team to check for checkmate
     * @return True if the specified team is in checkmate
     */
    public boolean isInCheckmate(TeamColor teamColor) {
        if (isInCheck(teamColor) == true && hasAnyValidMoves(teamColor) != true){
            return true;
        }
        return false;
    }

    public boolean isInStalemate(TeamColor teamColor) {
        if (isInCheck(teamColor) != true && hasAnyValidMoves(teamColor) != true){
            return true;
        }
        return false;
    }

    public void setBoard(ChessBoard board) {
        this.board = board;
    }

    public ChessBoard getBoard() {
        return board;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ChessGame chessGame = (ChessGame) o;
        return Objects.equals(board, chessGame.board) && teamTurn == chessGame.teamTurn;
    }

    @Override
    public int hashCode() {
        return Objects.hash(board, teamTurn);
    }
}
