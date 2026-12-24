package com.slatenote.app.ink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MathExpressionEvaluatorTest {

    @Test
    fun evaluatesArithmeticPowersFunctionsAndEqualsSuffix() {
        assertThat(MathExpressionEvaluator.evaluateFormatted("24 * 18 + sqrt(144) =")).isEqualTo("444")
        assertThat(MathExpressionEvaluator.evaluateFormatted("(3 + 5)^2 / 4")).isEqualTo("16")
        assertThat(MathExpressionEvaluator.evaluateFormatted("-7.5 + 2.5")).isEqualTo("-5")
        assertThat(MathExpressionEvaluator.evaluate("cos(0) + log(100)")).isWithin(1e-6).of(3.0)
    }

    @Test
    fun invalidOrDivisionByZeroReturnsNull() {
        assertThat(MathExpressionEvaluator.evaluateFormatted("10 / 0")).isNull()
        assertThat(MathExpressionEvaluator.evaluateFormatted("2 + * 3")).isNull()
        assertThat(MathExpressionEvaluator.evaluateFormatted("unknown(5)")).isNull()
        assertThat(MathExpressionEvaluator.evaluateFormatted("   =")).isNull()
    }
}
