package com.example.crypto_tracker.format

import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CoinFormattersTest {

    @Test
    fun aGainHasItsSignAndAnAmountEveryDigit() {
        assertEquals("+$1,250.00", formatGain(1250.0))
        assertEquals("-$3.20", formatGain(-3.2))
        assertEquals("1,250.5", formatAmount(1250.5))
        assertEquals("0.00012345", formatAmount(0.00012345))
        assertEquals("0,00012345", inputText(0.00012345, Locale.forLanguageTag("pt-BR")))
        assertEquals("1000000000000", inputText(1e12))
    }

    private val ptBr = Locale.forLanguageTag("pt-BR")
    private val spanish = Locale.forLanguageTag("es")

    @Test
    fun compact_usesTrillionBillionMillionSuffixes() {
        assertEquals("$1.25T", formatCompactPrice(1_250_000_000_000.0))
        assertEquals("$3.40B", formatCompactPrice(3_400_000_000.0))
        assertEquals("$850.50M", formatCompactPrice(850_500_000.0))
    }

    @Test
    fun compact_belowAMillionIsPlain() {
        assertEquals("$999", formatCompactPrice(999.4))
    }

    @Test
    fun compact_followsLocaleAndSuffixes() {
        val suffixes = CompactSuffixes(trillion = " tri", billion = " bi", million = " mi")

        assertEquals("US$3,40 bi", formatCompactPrice(3_400_000_000.0, PriceCurrency.USD, ptBr, suffixes))
    }

    @Test
    fun currency_formatsWithGroupingAndCents() {
        assertEquals("$60,000.50", formatPrice(60000.5))
    }

    @Test
    fun currency_englishLocaleKeepsTheDollarSign() {
        assertEquals("$60,000.50", formatPrice(60000.5, PriceCurrency.USD, Locale.ENGLISH))
    }

    @Test
    fun currency_portugueseUsesBrazilianSeparatorsAndStaysInDollars() {
        assertEquals("US$60.000,50", formatPrice(60000.5, PriceCurrency.USD, ptBr))
    }

    @Test
    fun reais_keepTheirSymbolInBothLanguages() {
        assertEquals("R$262.823,00", formatPrice(262823.0, PriceCurrency.BRL, ptBr))
        assertEquals("R$262,823.00", formatPrice(262823.0, PriceCurrency.BRL, Locale.ENGLISH))
        assertEquals("R$5.29T", formatCompactPrice(5_290_000_000_000.0, PriceCurrency.BRL, Locale.ENGLISH))
    }

    @Test
    fun euros_haveTheSymbolWhereEachLanguageWritesIt() {
        assertEquals("€49,713.00", formatPrice(49713.0, PriceCurrency.EUR, Locale.ENGLISH))
        assertEquals("€49.713,00", formatPrice(49713.0, PriceCurrency.EUR, ptBr))
        assertEquals("49.713,00\u00A0€", formatPrice(49713.0, PriceCurrency.EUR, spanish))
        assertEquals("49.713\u00A0€", formatShortPrice(49713.0, PriceCurrency.EUR, spanish))
        assertEquals("0,00000393\u00A0€", formatSmartPrice(0.00000393, PriceCurrency.EUR, spanish))
        assertEquals("+277,43\u00A0€", formatGain(277.43, PriceCurrency.EUR, spanish))
        assertEquals("194,46 mil M\u00A0€", formatCompactPrice(194_460_000_000.0, PriceCurrency.EUR, spanish, CompactSuffixes(billion = " mil M")))
    }

    @Test
    fun spanish_showsASymbolForEveryCurrency() {
        assertEquals("49.713,00\u00A0US$", formatPrice(49713.0, PriceCurrency.USD, spanish))
        assertEquals("49.713,00\u00A0R$", formatPrice(49713.0, PriceCurrency.BRL, spanish))
    }

    @Test
    fun exactPriceKeepsTheTypedDecimals() {
        assertEquals("$100,000.00", formatExactPrice(100000.0))
        assertEquals("$0.00000512", formatExactPrice(0.00000512))
        assertEquals("R$1.234,567", formatExactPrice(1234.567, PriceCurrency.BRL, ptBr))
    }

    @Test
    fun smartPriceNeverShowsACheapCoinAsZero() {
        assertEquals("$0.00000393", formatSmartPrice(0.00000393))
        assertEquals("$0.1235", formatSmartPrice(0.123456))
        assertEquals("$47,170.12", formatSmartPrice(47170.1234))
    }

    @Test
    fun aTinyFallIsShownAsNoChange() {
        assertEquals("+0.00%", formatChange(-0.004))
        assertEquals("-0.01%", formatChange(-0.006))
        assertEquals("+2,50%", formatChange(2.5, ptBr))
    }
}
