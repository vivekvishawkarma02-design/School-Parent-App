package com.example.parent.model

import kotlin.math.abs

enum class ChessColor { WHITE, BLACK }

enum class ChessPieceType(val symbolWhite: String, val symbolBlack: String, val materialValue: Int) {
    KING("♔", "♚", 10000),
    QUEEN("♕", "♛", 900),
    ROOK("♖", "♜", 500),
    BISHOP("♗", "♝", 330),
    KNIGHT("♘", "♞", 320),
    PAWN("♙", "♟", 100);

    fun symbolFor(color: ChessColor): String =
        if (color == ChessColor.WHITE) symbolWhite else symbolBlack
}

data class ChessPiece(
    val color: ChessColor,
    val type: ChessPieceType
)

data class ChessCoord(val row: Int, val col: Int) {
    fun isValid(): Boolean = row in 0..7 && col in 0..7
}

data class ChessMove(
    val from: ChessCoord,
    val to: ChessCoord,
    val captured: ChessPiece? = null
)

data class ChessBoardState(
    val board: List<List<ChessPiece?>>,
    val turn: ChessColor = ChessColor.WHITE,
    val moveCount: Int = 0,
    val whiteScore: Int = 0,
    val blackScore: Int = 0,
    val winner: ChessColor? = null,
    val lastMoveSummary: String = "Tap any white piece to start"
) {
    fun at(coord: ChessCoord): ChessPiece? =
        if (coord.isValid()) board[coord.row][coord.col] else null
}

/**
 * Pure Kotlin zero-dependency 8x8 Chess Engine for Parent App offline mode.
 * Supports legal piece movement (with automatic Queen promotion), captures, AI black moves,
 * and Pass-and-Play mode.
 */
object OfflineChessEngine {

    fun initialState(): ChessBoardState {
        val backRank = listOf(
            ChessPieceType.ROOK,
            ChessPieceType.KNIGHT,
            ChessPieceType.BISHOP,
            ChessPieceType.QUEEN,
            ChessPieceType.KING,
            ChessPieceType.BISHOP,
            ChessPieceType.KNIGHT,
            ChessPieceType.ROOK
        )
        val grid = MutableList(8) { r ->
            MutableList<ChessPiece?>(8) { c ->
                when (r) {
                    0 -> ChessPiece(ChessColor.BLACK, backRank[c])
                    1 -> ChessPiece(ChessColor.BLACK, ChessPieceType.PAWN)
                    6 -> ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN)
                    7 -> ChessPiece(ChessColor.WHITE, backRank[c])
                    else -> null
                }
            }
        }
        return ChessBoardState(board = grid.map { it.toList() })
    }

    fun legalTargetsFor(state: ChessBoardState, from: ChessCoord): List<ChessCoord> {
        if (state.winner != null) return emptyList()
        val piece = state.at(from) ?: return emptyList()
        if (piece.color != state.turn) return emptyList()

        val moves = mutableListOf<ChessCoord>()
        when (piece.type) {
            ChessPieceType.PAWN -> {
                val dir = if (piece.color == ChessColor.WHITE) -1 else 1
                val startRow = if (piece.color == ChessColor.WHITE) 6 else 1
                val step1 = ChessCoord(from.row + dir, from.col)
                if (step1.isValid() && state.at(step1) == null) {
                    moves += step1
                    val step2 = ChessCoord(from.row + dir * 2, from.col)
                    if (from.row == startRow && step2.isValid() && state.at(step2) == null) {
                        moves += step2
                    }
                }
                for (dc in listOf(-1, 1)) {
                    val diag = ChessCoord(from.row + dir, from.col + dc)
                    val target = state.at(diag)
                    if (diag.isValid() && target != null && target.color != piece.color) {
                        moves += diag
                    }
                }
            }
            ChessPieceType.KNIGHT -> {
                val jumps = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                jumps.forEach { (dr, dc) ->
                    val dest = ChessCoord(from.row + dr, from.col + dc)
                    val occ = state.at(dest)
                    if (dest.isValid() && (occ == null || occ.color != piece.color)) {
                        moves += dest
                    }
                }
            }
            ChessPieceType.BISHOP -> addSlidingMoves(state, from, piece.color, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), moves)
            ChessPieceType.ROOK -> addSlidingMoves(state, from, piece.color, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), moves)
            ChessPieceType.QUEEN -> addSlidingMoves(
                state,
                from,
                piece.color,
                listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
                moves
            )
            ChessPieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val dest = ChessCoord(from.row + dr, from.col + dc)
                        val occ = state.at(dest)
                        if (dest.isValid() && (occ == null || occ.color != piece.color)) {
                            moves += dest
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addSlidingMoves(
        state: ChessBoardState,
        from: ChessCoord,
        color: ChessColor,
        dirs: List<Pair<Int, Int>>,
        out: MutableList<ChessCoord>
    ) {
        dirs.forEach { (dr, dc) ->
            var r = from.row + dr
            var c = from.col + dc
            while (r in 0..7 && c in 0..7) {
                val dest = ChessCoord(r, c)
                val occ = state.at(dest)
                if (occ == null) {
                    out += dest
                } else {
                    if (occ.color != color) out += dest
                    break
                }
                r += dr
                c += dc
            }
        }
    }

    fun applyMove(state: ChessBoardState, from: ChessCoord, to: ChessCoord): ChessBoardState? {
        if (to !in legalTargetsFor(state, from)) return null
        val piece = state.at(from) ?: return null
        val captured = state.at(to)
        val nextGrid = state.board.map { it.toMutableList() }.toMutableList()

        val promotedType = if (piece.type == ChessPieceType.PAWN && (to.row == 0 || to.row == 7)) {
            ChessPieceType.QUEEN
        } else {
            piece.type
        }
        nextGrid[from.row][from.col] = null
        nextGrid[to.row][to.col] = piece.copy(type = promotedType)

        val captureVal = if (captured != null && captured.type != ChessPieceType.KING) captured.type.materialValue / 100 else 0
        val winner = if (captured?.type == ChessPieceType.KING) piece.color else null
        val nextTurn = if (piece.color == ChessColor.WHITE) ChessColor.BLACK else ChessColor.WHITE
        val summary = if (winner != null) {
            "${piece.color.name} wins by capturing King!"
        } else {
            "${piece.color.name} ${promotedType.name.lowercase()} -> ${'a' + to.col}${8 - to.row}"
        }

        return state.copy(
            board = nextGrid.map { it.toList() },
            turn = nextTurn,
            moveCount = state.moveCount + 1,
            whiteScore = state.whiteScore + if (piece.color == ChessColor.WHITE) captureVal else 0,
            blackScore = state.blackScore + if (piece.color == ChessColor.BLACK) captureVal else 0,
            winner = winner,
            lastMoveSummary = summary
        )
    }

    fun chooseBotMove(state: ChessBoardState): ChessMove? {
        if (state.winner != null) return null
        val candidates = mutableListOf<ChessMove>()
        for (r in 0..7) {
            for (c in 0..7) {
                val from = ChessCoord(r, c)
                val p = state.at(from) ?: continue
                if (p.color != state.turn) continue
                legalTargetsFor(state, from).forEach { to ->
                    candidates += ChessMove(from, to, state.at(to))
                }
            }
        }
        if (candidates.isEmpty()) return null
        return candidates.maxByOrNull { move ->
            val capScore = move.captured?.type?.materialValue ?: 0
            val centerBonus = 10 - (abs(3 - move.to.row) + abs(3 - move.to.col))
            capScore * 10 + centerBonus
        }
    }
}
