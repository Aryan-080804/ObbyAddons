package me.obbyaddons.client.command

class MathExpressionParser private constructor(private val input: String) {
    private var position = 0

    private fun expression(): Double {
        var value = term()
        while (true) {
            when {
                match('+') -> value += term()
                match('-') -> value -= term()
                else -> return value
            }
        }
    }

    private fun term(): Double {
        var value = unary()
        while (true) {
            when {
                match('*') -> value *= unary()
                match('/') -> {
                    val divisor = unary()
                    require(divisor != 0.0) { "Division by zero" }
                    value /= divisor
                }
                else -> return value
            }
        }
    }

    private fun unary(): Double = when {
        match('+') -> unary()
        match('-') -> -unary()
        else -> primary()
    }

    private fun primary(): Double {
        if (!match('(')) return number()
        val value = expression()
        require(match(')')) { "Missing closing parenthesis" }
        return value
    }

    private fun number(): Double {
        val start = position
        var decimalSeen = false
        while (position < input.length) {
            val current = input[position]
            when {
                current.isDigit() -> position++
                current == '.' && !decimalSeen -> {
                    decimalSeen = true
                    position++
                }
                else -> break
            }
        }
        require(position > start) { "Expected number" }
        return input.substring(start, position).toDouble()
    }

    private fun match(expected: Char): Boolean {
        if (input.getOrNull(position) != expected) return false
        position++
        return true
    }

    companion object {
        private val whitespace = Regex("""\s+""")

        @JvmStatic
        fun evaluate(input: String?): Double {
            require(input != null && !input.all(Character::isWhitespace)) { "Empty expression" }
            val parser = MathExpressionParser(whitespace.replace(input, ""))
            val result = parser.expression()
            require(parser.position == parser.input.length) { "Unexpected input" }
            return result
        }
    }
}
