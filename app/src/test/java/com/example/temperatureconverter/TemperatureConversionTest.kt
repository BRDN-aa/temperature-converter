package com.example.temperatureconverter

import org.junit.Assert.assertEquals
import org.junit.Test
import com.example.temperatureconverter.UnitOfTemperature.*

class TemperatureConversionTest {
    private fun assertValue(expected: Double, input: String, from: UnitOfTemperature, to: UnitOfTemperature) {
        val success = convertTemperature(input, from, to) as ConversionResult.Success
        assertEquals(expected, success.value, 1e-8)
    }

    @Test fun usualValues() {
        assertValue(32.0, "0", CELSIUS, FAHRENHEIT)
        assertValue(-40.0, "−40", FAHRENHEIT, CELSIUS)
        assertValue(0.0, "273,15", KELVIN, CELSIUS)
        assertValue(299.15, "78.8", FAHRENHEIT, KELVIN)
    }

    @Test fun includesAbsoluteZeroExactly() {
        assertValue(0.0, "-273.15", CELSIUS, KELVIN)
        assertValue(-273.15, "-459,67", FAHRENHEIT, CELSIUS)
        assertValue(-459.67, "0", KELVIN, FAHRENHEIT)
        assertEquals(ConversionResult.BelowAbsoluteZero, convertTemperature("-0.00001", KELVIN, CELSIUS))
        assertEquals(ConversionResult.BelowAbsoluteZero, convertTemperature("-459.6701", FAHRENHEIT, FAHRENHEIT))
    }

    @Test fun rejectsMissingMalformedAndOverflowingInput() {
        listOf("", "abc", "NaN", "Infinity", "1.2.3", "1e308").forEach {
            assertEquals(ConversionResult.InvalidNumber, convertTemperature(it, CELSIUS, FAHRENHEIT))
        }
    }

    @Test fun handlesIdenticalUnitsAndRoundsNearZeroForDisplay() {
        assertValue(36.6, " 36,6 ", CELSIUS, CELSIUS)
        assertValue(0.0, "-0.004", CELSIUS, CELSIUS)
    }
}
