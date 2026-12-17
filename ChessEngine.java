package com.chessmaster.ai;

import java.util.ArrayList;
import java.util.List;
github.com/im5199524-debug/ChessMasterAI_33/edit/main/ChessEngine.java
/**
 * A compact, self-contained chess engine: FEN parsing, full legal move
 * generation (castling, en passant, promotion, check detection), and a
 * fixed-depth minimax search with alpha-beta pruning.
 *
 * This is a genuine from-scratch engine meant for on-device, offline
 * analysis of positions you give it. It has no network access, does not
 * talk to Lichess/Chess.com, and is not designed to be hidden from
 * anyone — it's a plain "suggest a move for this position" feature.
 */
public class ChessEngine {

    // Board: 8x8, [rank][file]. rank 0 = rank "1", file 0 = file "a".
    // Uppercase = white, lowercase = black, '.' = empty.
    public char[][] board = new char[8][8];
    public boolean whiteToMove = true;
    public boolean whiteCanCastleK, whiteCanCastleQ, blackCanCastleK, blackCanCastleQ;
    public int enPassantFile = -1;
    public int enPassantRank = -1;

    public static class Move {
        public int fromFile, fromRank, toFile, toRank;
        public char promotion = 0; // 'q','r','b','n'
        public boolean isCastleK, isCastleQ, isEnPassant;

        Move(int ff, int fr, int tf, int tr) {
            fromFile = ff; fromRank = fr; toFile = tf; toRank = tr;
        }

        public String toUCI() {
            StringBuilder sb = new StringBuilder();
            sb.append((char) ('a' + fromFile)).append(fromRank + 1);
            sb.append((char) ('a' + toFile)).append(toRank + 1);
            if (promotion != 0) sb.append(promotion);
            return sb.toString();
        }
    }

    public void loadFEN(String fen) {
        for (char[] row : board) java.util.Arrays.fill(row, '.');
        String[] parts = fen.trim().split("\\s+");
        String[] ranks = parts[0].split("/");
        for (int r = 0; r < 8; r++) {
            int rank = 7 - r;
            int file = 0;
            for (char c : ranks[r].toCharArray()) {
                if (Character.isDigit(c)) file += (c - '0');
                else board[rank][file++] = c;
            }
        }
        whiteToMove = parts.length <= 1 || parts[1].equals("w");
        String castle = parts.length > 2 ? parts[2] : "-";
        whiteCanCastleK = castle.contains("K");
        whiteCanCastleQ = castle.contains("Q");
        blackCanCastleK = castle.contains("k");
        blackCanCastleQ = castle.contains("q");
        String ep = parts.length > 3 ? parts[3] : "-";
        if (!ep.equals("-") && ep.length() >= 2) {
            enPassantFile = ep.charAt(0) - 'a';
            enPassantRank = ep.charAt(1) - '1';
        } else {
            enPassantFile = -1;
            enPassantRank = -1;
        }
    }

    private boolean isWhite(char p) { return Character.isUpperCase(p); }
    private boolean isBlack(char p) { return Character.isLowerCase(p); }
    private boolean inBounds(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }

    private List<Move> pseudoLegalMoves() {
        List<Move> moves = new ArrayList<>();
        for (int r = 0; r < 8; r++) {
            for (int f = 0; f < 8; f++) {
                char p = board[r][f];
                if (p == '.') continue;
                if (whiteToMove != isWhite(p)) continue;
                switch (Character.toUpperCase(p)) {
                    case 'P': genPawnMoves(f, r, moves); break;
                    case 'N': genKnightMoves(f, r, moves); break;
                    case 'B': genSlidingMoves(f, r, moves, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1}}); break;
                    case 'R': genSlidingMoves(f, r, moves, new int[][]{{1,0},{-1,0},{0,1},{0,-1}}); break;
                    case 'Q': genSlidingMoves(f, r, moves, new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}); break;
                    case 'K': genKingMoves(f, r, moves); break;
                }
            }
        }
        return moves;
    }

    private void genPawnMoves(int f, int r, List<Move> moves) {
        int dir = whiteToMove ? 1 : -1;
        int startRank = whiteToMove ? 1 : 6;
        int promoRank = whiteToMove ? 7 : 0;
        if (inBounds(f, r + dir) && board[r + dir][f] == '.') {
            addPawnMove(f, r, f, r + dir, promoRank, moves);
            if (r == startRank && board[r + 2 * dir][f] == '.') {
                moves.add(new Move(f, r, f, r + 2 * dir));
            }
        }
        for (int df : new int[]{-1, 1}) {
            int nf = f + df, nr = r + dir;
            if (!inBounds(nf, nr)) continue;
            char target = board[nr][nf];
            if (target != '.' && (whiteToMove ? isBlack(target) : isWhite(target))) {
                addPawnMove(f, r, nf, nr, promoRank, moves);
            } else if (nf == enPassantFile && nr == enPassantRank && target == '.') {
                Move m = new Move(f, r, nf, nr);
                m.isEnPassant = true;
                moves.add(m);
            }
        }
    }

    private void addPawnMove(int f, int r, int tf, int tr, int promoRank, List<Move> moves) {
        if (tr == promoRank) {
            for (char promo : new char[]{'q', 'r', 'b', 'n'}) {
                Move m = new Move(f, r, tf, tr);
                m.promotion = promo;
                moves.add(m);
            }
        } else {
            moves.add(new Move(f, r, tf, tr));
        }
    }

    private void genKnightMoves(int f, int r, List<Move> moves) {
        int[][] deltas = {{1,2},{2,1},{-1,2},{-2,1},{1,-2},{2,-1},{-1,-2},{-2,-1}};
        for (int[] d : deltas) {
            int nf = f + d[0], nr = r + d[1];
            if (!inBounds(nf, nr)) continue;
            char target = board[nr][nf];
            if (target == '.' || (whiteToMove ? isBlack(target) : isWhite(target))) {
                moves.add(new Move(f, r, nf, nr));
            }
        }
    }

    private void genSlidingMoves(int f, int r, List<Move> moves, int[][] dirs) {
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (inBounds(nf, nr)) {
                char target = board[nr][nf];
                if (target == '.') {
                    moves.add(new Move(f, r, nf, nr));
                } else {
                    if (whiteToMove ? isBlack(target) : isWhite(target)) moves.add(new Move(f, r, nf, nr));
                    break;
                }
                nf += d[0]; nr += d[1];
            }
        }
    }

    private void genKingMoves(int f, int r, List<Move> moves) {
        for (int df = -1; df <= 1; df++) {
            for (int dr = -1; dr <= 1; dr++) {
                if (df == 0 && dr == 0) continue;
                int nf = f + df, nr = r + dr;
                if (!inBounds(nf, nr)) continue;
                char target = board[nr][nf];
                if (target == '.' || (whiteToMove ? isBlack(target) : isWhite(target))) {
                    moves.add(new Move(f, r, nf, nr));
                }
            }
        }
        int rank = whiteToMove ? 0 : 7;
        if (r == rank && f == 4) {
            boolean canK = whiteToMove ? whiteCanCastleK : blackCanCastleK;
            boolean canQ = whiteToMove ? whiteCanCastleQ : blackCanCastleQ;
            if (canK && board[rank][5] == '.' && board[rank][6] == '.'
                    && !isSquareAttacked(4, rank, !whiteToMove)
                    && !isSquareAttacked(5, rank, !whiteToMove)
                    && !isSquareAttacked(6, rank, !whiteToMove)) {
                Move m = new Move(4, rank, 6, rank);
                m.isCastleK = true;
                moves.add(m);
            }
            if (canQ && board[rank][3] == '.' && board[rank][2] == '.' && board[rank][1] == '.'
                    && !isSquareAttacked(4, rank, !whiteToMove)
                    && !isSquareAttacked(3, rank, !whiteToMove)
                    && !isSquareAttacked(2, rank, !whiteToMove)) {
                Move m = new Move(4, rank, 2, rank);
                m.isCastleQ = true;
                moves.add(m);
            }
        }
    }

    private boolean isSquareAttacked(int f, int r, boolean byWhite) {
        int dir = byWhite ? -1 : 1;
        for (int df : new int[]{-1, 1}) {
            int pf = f + df, pr = r + dir;
            if (inBounds(pf, pr)) {
                char p = board[pr][pf];
                if (byWhite && p == 'P') return true;
                if (!byWhite && p == 'p') return true;
            }
        }
        int[][] kd = {{1,2},{2,1},{-1,2},{-2,1},{1,-2},{2,-1},{-1,-2},{-2,-1}};
        for (int[] d : kd) {
            int nf = f + d[0], nr = r + d[1];
            if (inBounds(nf, nr)) {
                char p = board[nr][nf];
                if (byWhite && p == 'N') return true;
                if (!byWhite && p == 'n') return true;
            }
        }
        int[][] diag = {{1,1},{1,-1},{-1,1},{-1,-1}};
        for (int[] d : diag) {
            int nf = f + d[0], nr = r + d[1];
            while (inBounds(nf, nr)) {
                char p = board[nr][nf];
                if (p != '.') {
                    char up = Character.toUpperCase(p);
                    boolean isW = Character.isUpperCase(p);
                    if (isW == byWhite && (up == 'B' || up == 'Q')) return true;
                    break;
                }
                nf += d[0]; nr += d[1];
            }
        }
        int[][] str = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] d : str) {
            int nf = f + d[0], nr = r + d[1];
            while (inBounds(nf, nr)) {
                char p = board[nr][nf];
                if (p != '.') {
                    char up = Character.toUpperCase(p);
                    boolean isW = Character.isUpperCase(p);
                    if (isW == byWhite && (up == 'R' || up == 'Q')) return true;
                    break;
                }
                nf += d[0]; nr += d[1];
            }
        }
        for (int df = -1; df <= 1; df++) {
            for (int dr = -1; dr <= 1; dr++) {
                if (df == 0 && dr == 0) continue;
                int nf = f + df, nr = r + dr;
                if (inBounds(nf, nr)) {
                    char p = board[nr][nf];
                    if (byWhite && p == 'K') return true;
                    if (!byWhite && p == 'k') return true;
                }
            }
        }
        return false;
    }

    private int[] findKing(boolean white) {
        char k = white ? 'K' : 'k';
        for (int r = 0; r < 8; r++)
            for (int f = 0; f < 8; f++)
                if (board[r][f] == k) return new int[]{f, r};
        return null;
    }

    private static class UndoInfo {
        char captured;
        boolean prevWCK, prevWCQ, prevBCK, prevBCQ;
        int prevEPF, prevEPR;
        int epCapturedFile, epCapturedRank;
        char epCapturedPiece;
    }

    private UndoInfo makeMove(Move m) {
        UndoInfo u = new UndoInfo();
        u.prevWCK = whiteCanCastleK; u.prevWCQ = whiteCanCastleQ;
        u.prevBCK = blackCanCastleK; u.prevBCQ = blackCanCastleQ;
        u.prevEPF = enPassantFile; u.prevEPR = enPassantRank;

        char moving = board[m.fromRank][m.fromFile];
        u.captured = board[m.toRank][m.toFile];

        board[m.toRank][m.toFile] = moving;
        board[m.fromRank][m.fromFile] = '.';

        if (m.isEnPassant) {
            int capRank = whiteToMove ? m.toRank - 1 : m.toRank + 1;
            u.epCapturedFile = m.toFile;
            u.epCapturedRank = capRank;
            u.epCapturedPiece = board[capRank][m.toFile];
            board[capRank][m.toFile] = '.';
        }
        if (m.promotion != 0) {
            board[m.toRank][m.toFile] = whiteToMove ? Character.toUpperCase(m.promotion) : m.promotion;
        }
        if (m.isCastleK) {
            int rank = m.fromRank;
            board[rank][5] = board[rank][7];
            board[rank][7] = '.';
        }
        if (m.isCastleQ) {
            int rank = m.fromRank;
            board[rank][3] = board[rank][0];
            board[rank][0] = '.';
        }

        if (Character.toUpperCase(moving) == 'K') {
            if (whiteToMove) { whiteCanCastleK = false; whiteCanCastleQ = false; }
            else { blackCanCastleK = false; blackCanCastleQ = false; }
        }
        if (m.fromFile == 0 && m.fromRank == 0) whiteCanCastleQ = false;
        if (m.fromFile == 7 && m.fromRank == 0) whiteCanCastleK = false;
        if (m.fromFile == 0 && m.fromRank == 7) blackCanCastleQ = false;
        if (m.fromFile == 7 && m.fromRank == 7) blackCanCastleK = false;

        if (Character.toUpperCase(moving) == 'P' && Math.abs(m.toRank - m.fromRank) == 2) {
            enPassantFile = m.fromFile;
            enPassantRank = (m.fromRank + m.toRank) / 2;
        } else {
            enPassantFile = -1; enPassantRank = -1;
        }

        whiteToMove = !whiteToMove;
        return u;
    }

    private void undoMove(Move m, UndoInfo u) {
        whiteToMove = !whiteToMove;
        char moved = board[m.toRank][m.toFile];
        if (m.promotion != 0) moved = whiteToMove ? 'P' : 'p';

        board[m.fromRank][m.fromFile] = moved;
        board[m.toRank][m.toFile] = u.captured;

        if (m.isEnPassant) {
            board[m.toRank][m.toFile] = '.';
            board[u.epCapturedRank][u.epCapturedFile] = u.epCapturedPiece;
        }
        if (m.isCastleK) {
            int rank = m.fromRank;
            board[rank][7] = board[rank][5];
            board[rank][5] = '.';
        }
        if (m.isCastleQ) {
            int rank = m.fromRank;
            board[rank][0] = board[rank][3];
            board[rank][3] = '.';
        }

        whiteCanCastleK = u.prevWCK; whiteCanCastleQ = u.prevWCQ;
        blackCanCastleK = u.prevBCK; blackCanCastleQ = u.prevBCQ;
        enPassantFile = u.prevEPF; enPassantRank = u.prevEPR;
    }

    public List<Move> legalMoves() {
        List<Move> pseudo = pseudoLegalMoves();
        List<Move> legal = new ArrayList<>();
        boolean sideWhite = whiteToMove;
        for (Move m : pseudo) {
            UndoInfo u = makeMove(m);
            int[] king = findKing(sideWhite);
            boolean inCheck = king != null && isSquareAttacked(king[0], king[1], !sideWhite);
            undoMove(m, u);
            if (!inCheck) legal.add(m);
        }
        return legal;
    }

    public boolean isInCheck() {
        int[] king = findKing(whiteToMove);
        return king != null && isSquareAttacked(king[0], king[1], !whiteToMove);
    }

    private static final int[][] PAWN_TABLE = {
        {0,0,0,0,0,0,0,0},
        {5,10,10,-20,-20,10,10,5},
        {5,-5,-10,0,0,-10,-5,5},
        {0,0,0,20,20,0,0,0},
        {5,5,10,25,25,10,5,5},
        {10,10,20,30,30,20,10,10},
        {50,50,50,50,50,50,50,50},
        {0,0,0,0,0,0,0,0}
    };

    private int pieceValue(char p) {
        switch (Character.toUpperCase(p)) {
            case 'P': return 100;
            case 'N': return 320;
            case 'B': return 330;
            case 'R': return 500;
            case 'Q': return 900;
            case 'K': return 20000;
        }
        return 0;
    }

    private int evaluate() {
        int score = 0;
        for (int r = 0; r < 8; r++) {
            for (int f = 0; f < 8; f++) {
                char p = board[r][f];
                if (p == '.') continue;
                int val = pieceValue(p);
                if (isWhite(p)) {
                    score += val;
                    if (Character.toUpperCase(p) == 'P') score += PAWN_TABLE[r][f];
                } else {
                    score -= val;
                    if (Character.toUpperCase(p) == 'P') score -= PAWN_TABLE[7 - r][f];
                }
            }
        }
        return score;
    }

    private int minimax(int depth, int alpha, int beta) {
        List<Move> moves = legalMoves();
        boolean maximizing = whiteToMove;
        if (moves.isEmpty()) {
            if (isInCheck()) return maximizing ? -100000 : 100000;
            return 0;
        }
        if (depth == 0) return evaluate();

        if (maximizing) {
            int best = Integer.MIN_VALUE;
            for (Move m : moves) {
                UndoInfo u = makeMove(m);
                int val = minimax(depth - 1, alpha, beta);
                undoMove(m, u);
                best = Math.max(best, val);
                alpha = Math.max(alpha, val);
                if (beta <= alpha) break;
            }
            return best;
        } else {
            int best = Integer.MAX_VALUE;
            for (Move m : moves) {
                UndoInfo u = makeMove(m);
                int val = minimax(depth - 1, alpha, beta);
                undoMove(m, u);
                best = Math.min(best, val);
                beta = Math.min(beta, val);
                if (beta <= alpha) break;
            }
            return best;
        }
    }

    /** True if the side to move has no legal moves (checkmate or stalemate). */
    public boolean isGameOver() {
        return legalMoves().isEmpty();
    }

    /**
     * Searches to the given ply depth and returns the best move for the
     * side to move, or null if the game is already over.
     */
    public Move findBestMove(int depth) {
        List<Move> moves = legalMoves();
        if (moves.isEmpty()) return null;
        boolean maximizing = whiteToMove;
        Move best = null;
        int bestVal = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (Move m : moves) {
            UndoInfo u = makeMove(m);
            int val = minimax(depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
            undoMove(m, u);
            if (maximizing && val > bestVal) { bestVal = val; best = m; }
            if (!maximizing && val < bestVal) { bestVal = val; best = m; }
        }
        return best;
    }
}
