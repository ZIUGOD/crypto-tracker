package com.example.crypto_tracker.ui.wallet

import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.PortfolioStore
import com.example.crypto_tracker.wallet.Money
import com.example.crypto_tracker.wallet.WalletStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class WalletViewModelTest {
    private val file = "id,date,amount_msat,amount_fiat\na,2024-01-01T00:00:00Z,100000000000,100.0000 BRL\n" +
        "b,2024-01-02T00:00:00Z,100000000000,200.0000 BRL\n"
    private val store = WalletStore()
    private val portfolio = PortfolioStore()
    private var currency = PriceCurrency.BRL
    private var content: () -> String = { file }
    private val day = mapOf(PriceCurrency.BRL to 500.0, PriceCurrency.USD to 100.0)

    private var whilePricing: () -> Unit = {}

    private fun viewModel() = WalletViewModel(
        store, portfolio, { entries, onProgress ->
            onProgress(2, 3)
            whilePricing()
            entries.map { it.copy(dayPrices = day) }
        }, { currency }, { content() }
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theLookUpOfPricesTellsHowFarItIs() {
        val model = viewModel()
        var shown: WalletImport? = null
        whilePricing = { shown = model.import.value }

        model.read("file")

        assertEquals(WalletImport.Pricing(2, 3), shown)
        assertTrue(model.import.value is WalletImport.Preview)
    }

    @Test
    fun nothingIsSavedBeforeThePreviewIsAccepted() {
        portfolio.put(Holding("bitcoin", "BTC", "Bitcoin", 9.0))
        val viewModel = viewModel().apply { read("file") }

        val preview = viewModel.import.value as WalletImport.Preview
        assertEquals(2, preview.newCount)
        assertTrue(preview.replacesTyped)
        assertEquals(9.0, portfolio.holdings.value.single().amount, 0.0)

        viewModel.accept()
        val holding = portfolio.holdings.value.single()
        assertEquals(2.0, holding.amount, 0.0)
        assertEquals(150.0, holding.averagePrice!!, 1e-9)
        assertEquals(PriceCurrency.BRL, holding.currency)
    }

    @Test
    fun aCorrectionAndAChangeOfCurrencyReachThePortfolio() {
        val viewModel = viewModel().apply { read("file"); accept() }
        viewModel.update(store.entries.value.first { it.id == "b" }.copy(paid = Money(300.0, PriceCurrency.BRL)))
        assertEquals(200.0, portfolio.holdings.value.single().averagePrice!!, 1e-9)

        currency = PriceCurrency.USD
        viewModel.refresh()
        assertEquals(40.0, portfolio.holdings.value.single().averagePrice!!, 1e-9)
        assertEquals(PriceCurrency.USD, portfolio.holdings.value.single().currency)

        viewModel.read("file") // The same file again brings nothing new and loses no correction.
        assertEquals(0, (viewModel.import.value as WalletImport.Preview).newCount)
        viewModel.accept()
        assertEquals(40.0, portfolio.holdings.value.single().averagePrice!!, 1e-9)
    }

    @Test
    fun everyFailureHasItsReasonAndChangesNothing() {
        val viewModel = viewModel()
        fun reason() = viewModel.run { read("file"); (import.value as WalletImport.Failed).reason }
        content = { "hello" }
        assertEquals(WalletImportError.UNKNOWN_FORMAT, reason())
        content = { "id,date,amount_msat\n" }
        assertEquals(WalletImportError.EMPTY, reason())
        content = { throw IOException() }
        assertEquals(WalletImportError.UNREADABLE, reason())
        assertTrue(store.entries.value.isEmpty() && portfolio.holdings.value.isEmpty())
    }

    @Test
    fun removingTheHistoryTakesItsBitcoinAndLeavesOtherCoins() {
        portfolio.put(Holding("solana", "SOL", "Solana", 1.0))
        viewModel().apply { read("file"); accept(); removeAll() }
        assertEquals(listOf("solana"), portfolio.holdings.value.map { it.coinId })
        assertTrue(store.entries.value.isEmpty())
    }
}
