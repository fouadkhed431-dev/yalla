package com.yalla.games.chess

enum class ChessSide { WHITE, BLACK }
enum class ChessType { KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN }
data class ChessPiece(val side: ChessSide, val type: ChessType)
data class ChessSquare(val row: Int, val col: Int)
data class ChessMove(val from: ChessSquare, val to: ChessSquare, val promotion: ChessType? = null, val castle: Boolean = false, val enPassant: Boolean = false)
data class ChessState(
    val board: List<List<ChessPiece?>>,
    val turn: ChessSide = ChessSide.WHITE,
    val winner: ChessSide? = null,
    val draw: Boolean = false,
    val enPassantTarget: ChessSquare? = null,
    val whiteKingMoved: Boolean = false,
    val blackKingMoved: Boolean = false,
    val whiteRookMoved: Set<Int> = emptySet(),
    val blackRookMoved: Set<Int> = emptySet(),
    val message: String = "White to move"
)

object ChessEngine {
    fun newGame(): ChessState {
        val b = MutableList(8) { MutableList<ChessPiece?>(8) { null } }
        val back = listOf(ChessType.ROOK, ChessType.KNIGHT, ChessType.BISHOP, ChessType.QUEEN, ChessType.KING, ChessType.BISHOP, ChessType.KNIGHT, ChessType.ROOK)
        for (c in 0..7) {
            b[0][c] = ChessPiece(ChessSide.BLACK, back[c]); b[1][c] = ChessPiece(ChessSide.BLACK, ChessType.PAWN)
            b[6][c] = ChessPiece(ChessSide.WHITE, ChessType.PAWN); b[7][c] = ChessPiece(ChessSide.WHITE, back[c])
        }
        return ChessState(b.map { it.toList() })
    }

    fun legalMoves(s: ChessState, from: ChessSquare? = null): List<ChessMove> {
        if (s.winner != null || s.draw) return emptyList()
        val pseudo = mutableListOf<ChessMove>()
        for (r in 0..7) for (c in 0..7) {
            val p = s.board[r][c] ?: continue
            if (p.side != s.turn || (from != null && from != ChessSquare(r,c))) continue
            pseudo += pseudoMoves(s, ChessSquare(r,c), p)
        }
        return pseudo.filter { move ->
            val next = applyUnchecked(s, move)
            !inCheck(next, s.turn)
        }
    }

    fun play(s: ChessState, move: ChessMove): ChessState {
        require(move in legalMoves(s)) { "Illegal chess move" }
        val next = applyUnchecked(s, move)
        val side = next.turn
        val check = inCheck(next, side)
        val noMoves = legalMoves(next).isEmpty()
        return when {
            check && noMoves -> next.copy(winner = s.turn, message = if (s.turn == ChessSide.WHITE) "White wins by checkmate" else "Black wins by checkmate")
            !check && noMoves -> next.copy(draw = true, message = "Draw by stalemate")
            check -> next.copy(message = if (side == ChessSide.WHITE) "White is in check" else "Black is in check")
            else -> next.copy(message = if (side == ChessSide.WHITE) "White to move" else "Black to move")
        }
    }

    fun inCheck(s: ChessState, side: ChessSide): Boolean {
        val king = findKing(s, side) ?: return true
        val enemy = if (side == ChessSide.WHITE) ChessSide.BLACK else ChessSide.WHITE
        for (r in 0..7) for (c in 0..7) {
            val p = s.board[r][c] ?: continue
            if (p.side == enemy && attacks(s, ChessSquare(r,c), king, p)) return true
        }
        return false
    }

    private fun findKing(s: ChessState, side: ChessSide): ChessSquare? {
        for (r in 0..7) for (c in 0..7) if (s.board[r][c] == ChessPiece(side, ChessType.KING)) return ChessSquare(r,c)
        return null
    }
    private fun inside(r:Int,c:Int)=r in 0..7 && c in 0..7
    private fun clear(b:List<List<ChessPiece?>>, a:ChessSquare, z:ChessSquare):Boolean {
        val dr=(z.row-a.row).compareTo(0); val dc=(z.col-a.col).compareTo(0)
        var r=a.row+dr; var c=a.col+dc
        while(r!=z.row || c!=z.col) { if(b[r][c]!=null)return false; r+=dr;c+=dc }
        return true
    }
    private fun attacks(s:ChessState, a:ChessSquare, z:ChessSquare, p:ChessPiece):Boolean {
        val dr=z.row-a.row; val dc=z.col-a.col
        return when(p.type) {
            ChessType.PAWN -> dr == (if(p.side==ChessSide.WHITE) -1 else 1) && kotlin.math.abs(dc)==1
            ChessType.KNIGHT -> kotlin.math.abs(dr)*kotlin.math.abs(dc)==2
            ChessType.KING -> maxOf(kotlin.math.abs(dr),kotlin.math.abs(dc))==1
            ChessType.BISHOP -> kotlin.math.abs(dr)==kotlin.math.abs(dc) && dr!=0 && clear(s.board,a,z)
            ChessType.ROOK -> (dr==0 || dc==0) && (dr!=0 || dc!=0) && clear(s.board,a,z)
            ChessType.QUEEN -> ((kotlin.math.abs(dr)==kotlin.math.abs(dc) && dr!=0) || ((dr==0 || dc==0) && (dr!=0 || dc!=0))) && clear(s.board,a,z)
        }
    }
    private fun pseudoMoves(s:ChessState, a:ChessSquare, p:ChessPiece):List<ChessMove> {
        val out= mutableListOf<ChessMove>(); val b=s.board
        fun add(r:Int,c:Int) { if(inside(r,c) && b[r][c]?.side!=p.side) out+=ChessMove(a,ChessSquare(r,c), if(p.type==ChessType.PAWN && (r==0 || r==7)) ChessType.QUEEN else null) }
        when(p.type) {
            ChessType.PAWN -> {
                val d=if(p.side==ChessSide.WHITE)-1 else 1; val start=if(p.side==ChessSide.WHITE)6 else 1
                if(inside(a.row+d,a.col) && b[a.row+d][a.col]==null) {
                    add(a.row+d,a.col)
                    if(a.row==start && b[a.row+2*d][a.col]==null) add(a.row+2*d,a.col)
                }
                for(dc in listOf(-1,1)) if(inside(a.row+d,a.col+dc)) {
                    val target=b[a.row+d][a.col+dc]
                    if(target!=null && target.side!=p.side) add(a.row+d,a.col+dc)
                    else if(s.enPassantTarget==ChessSquare(a.row+d,a.col+dc)) out+=ChessMove(a,ChessSquare(a.row+d,a.col+dc),enPassant=true)
                }
            }
            ChessType.KNIGHT -> for((dr,dc) in listOf(-2 to -1,-2 to 1,-1 to -2,-1 to 2,1 to -2,1 to 2,2 to -1,2 to 1)) add(a.row+dr,a.col+dc)
            ChessType.KING -> for(dr in -1..1) for(dc in -1..1) if(dr!=0||dc!=0)add(a.row+dr,a.col+dc)
            else -> {
                val dirs=when(p.type){ChessType.BISHOP->listOf(-1 to -1,-1 to 1,1 to -1,1 to 1);ChessType.ROOK->listOf(-1 to 0,1 to 0,0 to -1,0 to 1);else->listOf(-1 to -1,-1 to 1,1 to -1,1 to 1,-1 to 0,1 to 0,0 to -1,0 to 1)}
                for((dr,dc) in dirs){var r=a.row+dr;var c=a.col+dc;while(inside(r,c)){if(b[r][c]==null)add(r,c) else {if(b[r][c]?.side!=p.side)add(r,c);break};r+=dr;c+=dc}}
            }
        }
        if(p.type==ChessType.KING && !inCheck(s,p.side)) {
            val row=if(p.side==ChessSide.WHITE)7 else 0
            val kingMoved=if(p.side==ChessSide.WHITE)s.whiteKingMoved else s.blackKingMoved
            val rookMoved=if(p.side==ChessSide.WHITE)s.whiteRookMoved else s.blackRookMoved
            if(a==ChessSquare(row,4) && !kingMoved) {
                if(0 !in rookMoved && b[row][7]==ChessPiece(p.side,ChessType.ROOK) && b[row][5]==null && b[row][6]==null &&
                    !attacked(s,ChessSquare(row,5),p.side) && !attacked(s,ChessSquare(row,6),p.side)) out+=ChessMove(a,ChessSquare(row,6),castle=true)
                if(7 !in rookMoved && b[row][0]==ChessPiece(p.side,ChessType.ROOK) && b[row][1]==null && b[row][2]==null && b[row][3]==null &&
                    !attacked(s,ChessSquare(row,3),p.side) && !attacked(s,ChessSquare(row,2),p.side)) out+=ChessMove(a,ChessSquare(row,2),castle=true)
            }
        }
        return out
    }
    private fun attacked(s:ChessState, sq:ChessSquare, side:ChessSide):Boolean {
        val enemy=if(side==ChessSide.WHITE)ChessSide.BLACK else ChessSide.WHITE
        for(r in 0..7)for(c in 0..7){val p=s.board[r][c]?:continue;if(p.side==enemy && attacks(s,ChessSquare(r,c),sq,p))return true}
        return false
    }
    private fun applyUnchecked(s:ChessState,m:ChessMove):ChessState {
        val b=s.board.map{it.toMutableList()}; val p=b[m.from.row][m.from.col]!!
        b[m.from.row][m.from.col]=null
        if(m.enPassant)b[m.from.row][m.to.col]=null
        b[m.to.row][m.to.col]=p.copy(type=m.promotion?:p.type)
        if(m.castle){val row=m.from.row;if(m.to.col==6){b[row][5]=b[row][7];b[row][7]=null}else{b[row][3]=b[row][0];b[row][0]=null}}
        val ep=if(p.type==ChessType.PAWN && kotlin.math.abs(m.to.row-m.from.row)==2)ChessSquare((m.from.row+m.to.row)/2,m.from.col) else null
        val whiteR=if(p.side==ChessSide.WHITE)s.whiteRookMoved else s.blackRookMoved
        val updatedR=if(p.type==ChessType.ROOK && m.from.col in listOf(0,7) && m.from.row==(if(p.side==ChessSide.WHITE)7 else 0)) whiteR+m.from.col else whiteR
        return s.copy(board=b.map{it.toList()},turn=if(s.turn==ChessSide.WHITE)ChessSide.BLACK else ChessSide.WHITE,
            enPassantTarget=ep,
            whiteKingMoved=s.whiteKingMoved || (p.side==ChessSide.WHITE && p.type==ChessType.KING),
            blackKingMoved=s.blackKingMoved || (p.side==ChessSide.BLACK && p.type==ChessType.KING),
            whiteRookMoved=if(p.side==ChessSide.WHITE)updatedR else s.whiteRookMoved,
            blackRookMoved=if(p.side==ChessSide.BLACK)updatedR else s.blackRookMoved)
    }
}
