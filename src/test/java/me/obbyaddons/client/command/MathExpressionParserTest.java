package me.obbyaddons.client.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MathExpressionParserTest {
    @Test
    void preservesPrecedenceAssociativityAndWhitespaceHandling() {
        assertEquals(14.0, MathExpressionParser.evaluate("2 + 3 * 4"));
        assertEquals(-5.0, MathExpressionParser.evaluate("-(2 + .5) * +2"));
        assertEquals(2.0, MathExpressionParser.evaluate("16 / 4 / 2"));
        assertEquals(13.0, MathExpressionParser.evaluate("1\t2 + 1."));
    }

    @Test
    void preservesErrorsConsumedByCalcCommand() {
        assertError("Empty expression", null);
        assertError("Division by zero", "1 / -0");
        assertError("Missing closing parenthesis", "(1+2");
        assertError("Unexpected input", "1e2");
        assertError("Expected number", "1+");
    }

    private static void assertError(String message, String expression) {
        assertEquals(message, assertThrows(IllegalArgumentException.class,
                () -> MathExpressionParser.evaluate(expression)).getMessage());
    }
}
