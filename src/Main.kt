// 演算子の種類を列挙
enum class BinOp { ADD, SUB, MUL, DIV }

// 式の抽象構文木
sealed class Expr {
    abstract fun eval(): Int
}

data class Num(val value: Int) : Expr() {
    override fun eval() = value
}

data class BinExpr(val op: BinOp, val left: Expr, val right: Expr) : Expr() {
    override fun eval(): Int {
        val l = left.eval()
        val r = right.eval()
        return when (op) {
            BinOp.ADD -> l + r
            BinOp.SUB -> l - r
            BinOp.MUL -> l * r
            BinOp.DIV -> {
                if (r == 0) throw ArithmeticException("ゼロ除算エラー")
                l / r
            }
        }
    }
}

// トークン定義
data class Token(val type: TokenType, val value: String = "")

enum class TokenType {
    NUMBER, PLUS, MINUS, STAR, SLASH, LPAREN, RPAREN, EOF
}

// 字句解析器
class Lexer(private val input: String) {
    private var pos = 0
    private fun peek() = input.getOrNull(pos)

    fun nextToken(): Token {
        while (true) {
            when (val c = peek()) {
                null -> return Token(TokenType.EOF)
                ' ', '\t', '\n', '\r' -> pos++
                '+' -> return Token(TokenType.PLUS, "+").also { pos++ }
                '-' -> return Token(TokenType.MINUS, "-").also { pos++ }
                '*' -> return Token(TokenType.STAR, "*").also { pos++ }
                '/' -> return Token(TokenType.SLASH, "/").also { pos++ }
                '(' -> return Token(TokenType.LPAREN, "(").also { pos++ }
                ')' -> return Token(TokenType.RPAREN, ")").also { pos++ }
                in '0'..'9' -> {
                    val start = pos
                    while (peek()?.isDigit() == true) pos++
                    return Token(TokenType.NUMBER, input.substring(start, pos))
                }
                else -> throw IllegalArgumentException("未知の文字: '$c' at position $pos")
            }
        }
    }
}

// 構文解析器
class Parser(private val lexer: Lexer) {
    private var current = lexer.nextToken()

    private fun eat(type: TokenType) {
        if (current.type == type) {
            current = lexer.nextToken()
        } else {
            throw IllegalStateException("構文エラー: 期待=$type, 実際=${current.type}")
        }
    }

    fun parse() = parseExpr()

    // 汎用的な二項演算子パーサー
    private fun parseBinary(
        nextLevel: () -> Expr,
        tokenOps: List<Pair<TokenType, BinOp>>
    ): Expr {
        var node = nextLevel()
        val tokenMap = tokenOps.toMap()

        while (current.type in tokenMap.keys) {
            val op = tokenMap[current.type]
            eat(current.type)
            op?.let { node = BinExpr(it, node, nextLevel()) }
        }
        return node
    }

    // 加算・減算（優先度: 低）
    private fun parseExpr() = parseBinary(
        nextLevel = ::parseTerm,
        tokenOps = listOf(TokenType.PLUS to BinOp.ADD),
    )

    // 乗算・除算（優先度: 高）
    private fun parseTerm() = parseBinary(
        nextLevel =::parseFactor,
        tokenOps = listOf(TokenType.PLUS to BinOp.SUB),
    )

    // 数値・括弧
    private fun parseFactor(): Expr {
        return when (current.type) {
            TokenType.NUMBER -> {
                val value = current.value.toInt()
                eat(TokenType.NUMBER)
                Num(value)
            }
            TokenType.LPAREN -> {
                eat(TokenType.LPAREN)
                val expr = parseExpr()
                eat(TokenType.RPAREN)
                expr
            }
            else -> throw IllegalStateException(
                "構文エラー: unexpected ${current.type}"
            )
        }
    }
}

// メイン
object Main {
    @JvmStatic
    fun main(args: Array<String>) {
        val testCases = listOf(
            "2 - 1" to 1,
            "10 + 5 * 2" to 20,
            "3 + 4 * 2 - 1" to 10,
            "(3 + 4) * 2" to 14,
            "10 - 2 - 3" to 5,
            "100 / 10 / 2" to 5,
            "5 / 2" to 2,
            "0 / 2" to 0,
            "20 - 10 / 2" to 15,
            "(20 - 10) / 2" to 5
        )

        println("=== 正常なテスト ===")
        testCases.forEach { (input, expected) ->
            try {
                val result = Parser(Lexer(input)).parse().eval()
                val status = if (result == expected) "✓" else "✗"
                println("$status $input = $result (期待値: $expected)")
            } catch (e: Exception) {
                println("✗ $input → エラー: ${e.message}")
            }
        }

        println("\n=== エラーケース ===")
        listOf("10 / 0", "5 + (10 / 0)").forEach { input ->
            try {
                Parser(Lexer(input)).parse().eval()
                println("✗ $input → エラーが発生すべき")
            } catch (e: ArithmeticException) {
                println("✓ $input → ${e.message}")
            }
        }
    }
}