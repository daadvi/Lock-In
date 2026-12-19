package com.example.service

import android.content.Context

object BankingSecurityHelper {
    private val handler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    @Volatile internal var bankingInForeground = false
        private set
    @Volatile private var resumeTask: Runnable? = null

    fun shouldSuspendProtection() = bankingInForeground || resumeTask != null

    @Synchronized fun onForegroundChanged(context: Context, packageName: String) {
        if (packageName == "android" || packageName.contains("systemui") ||
            packageName.contains("inputmethod") || packageName.contains("keyboard")) return
        val banking = isBankingOrFinancialApp(packageName)
        if (banking == bankingInForeground) return
        val app = context.applicationContext
        if (banking) {
            bankingInForeground = true
            resumeTask?.let { handler.removeCallbacks(it) }
            resumeTask = null
            LockInAccessibilityService.instance?.setBankingIsolationMode(true)
            LimitTimerManager.stopTimer(app)
            app.stopService(android.content.Intent(app, FloatingIslandService::class.java))
            LockInVpnManager.stopVpn(app)
        } else {
            val task = object : Runnable {
                override fun run() = synchronized(this@BankingSecurityHelper) {
                    if (resumeTask !== this || bankingInForeground) return@synchronized
                    resumeTask = null
                    LockInAccessibilityService.instance?.setBankingIsolationMode(false)
                    LockInAccessibilityService.instance?.recheckForeground()
                    if (LockInVpnManager.isVpnEnabled.value && !LockInVpnManager.isPermissionRequired(app)) {
                        LockInVpnManager.startVpn(app)
                    }
                }
            }
            resumeTask = task
            bankingInForeground = false
            handler.postDelayed(task, 8000L)
        }
    }

    /**
     * Comprehensive registry of Brazilian and major international banking / fintech packages.
     */
    val allKnownBankingPackages: Set<String> get() = KNOWN_BANKING_PACKAGES

    private val KNOWN_BANKING_PACKAGES = setOf(
        // Caixa Econômica Federal (All official apps)
        "br.com.gabba.caixa",
        "br.com.gabba.Caixa",
        "br.gov.caixa.tem",
        "br.gov.caixa.atendimentocidadao",
        "br.gov.caixa.fgts.trabalhador",
        "br.gov.caixa.cartoes",
        "br.gov.caixa.habitacao",
        "br.gov.caixa.ib",
        "br.gov.caixa.loterias",
        "br.gov.caixa.previdencia",
        "br.gov.caixa.seguros",
        "br.gov.caixa.beneficios",
        "br.com.caixa.dpm",
        "br.com.caixaseguros.seguroauto",
        // Nubank
        "com.nu.production",
        "com.nubank",
        // Itaú
        "com.itau",
        "com.itau.personnalite",
        "com.itau.empresas",
        "com.itau.investimentos",
        "com.itau.cartoes",
        "com.itau.iti",
        // Bradesco
        "com.bradesco",
        "com.bradesco.cartoes",
        "com.bradesco.prime",
        "com.bradesco.empresas",
        "br.com.bradesco.next",
        "br.com.bradesco.digiconta",
        // Banco do Brasil
        "br.com.bb.android",
        "br.com.bb.investimentos",
        "br.com.bb.cartoes",
        // Santander
        "com.santander.app",
        "com.santander.app.way",
        "com.santander.empresas",
        // Inter
        "br.com.intermedium",
        "br.com.bancointer.interpag",
        // C6 Bank
        "com.c6bank.app",
        "com.c6bank.empresas",
        // Mercado Pago
        "com.mercadopago.wallet",
        "com.mercadolibre",
        // Checkout and return from external banking apps
        "com.shopee.br",
        // PicPay
        "com.picpay",
        // PagBank / PagSeguro
        "br.com.uol.ps.myaccount",
        "br.com.uol.ps",
        // Neon
        "br.com.neon",
        // BTG Pactual
        "com.btg.pactual.banking",
        "com.btg.pactual.investimentos",
        // XP Investimentos / Rico / Clear
        "br.com.xp.investimentos",
        "br.com.xp.carteira",
        "br.com.rico",
        "br.com.clear",
        // Banco Pan
        "br.com.bancopan.pan",
        // Cooperativas
        "br.com.sicoobnet",
        "br.com.sicredi.mobile",
        "br.com.banrisul.mobile",
        "br.com.banrisul.office",
        "br.com.safra.mobile",
        "br.com.safrapay",
        // BMG, Daycoval, Will, Agibank
        "br.com.bmg.mobile",
        "br.com.daycoval.mobile",
        "com.willbank.app",
        "br.com.agibank",
        "br.com.original.bank",
        // Adquirentes e Pagamentos
        "co.stone.ton",
        "br.com.stone",
        "io.cloudwalk.infinitepay",
        "com.infinitepay.app",
        "br.com.cielo.mobile",
        "br.com.rede.app",
        // Cripto & Global Fintechs
        "com.binance.dev",
        "com.coinbase.android",
        "com.revolut.revolut",
        "com.wise",
        "com.nomad",
        "com.avenue",
        "br.com.mercadobitcoin.app",
        "br.gov.meugovbr"
    )

    @Synchronized fun init(context: Context) {
        resumeTask?.let { handler.removeCallbacks(it) }
        resumeTask = null
        bankingInForeground = false
        PaymentAppDetector.init(context)
        // Discard manual-pause flags saved by older versions.
        context.getSharedPreferences("lock_in_banking_security_prefs", Context.MODE_PRIVATE)
            .edit().remove("banking_pause_until_epoch").remove("accessibility_restore_required").apply()
    }

    /**
     * Checks if a given package is a banking or financial app that must be
     * completely exempted from any accessibility inspection or overlay.
     */
    fun isBankingOrFinancialApp(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        if (PaymentAppDetector.contains(packageName)) return true

        // 1. Direct match in known banking registry
        if (KNOWN_BANKING_PACKAGES.contains(lower)) {
            return true
        }

        // 2. Strict prefix match for all government & Caixa apps
        if (lower.startsWith("br.gov.caixa.") || lower.startsWith("br.com.caixa.")) {
            return true
        }

        // 3. Heuristic package keywords commonly used by banking and financial SDKs
        if (lower.contains("caixa") ||
            lower.contains("gabba") ||
            lower.contains(".bank") ||
            lower.contains(".banco") ||
            lower.contains("bancodobrasil") ||
            lower.contains("bradesco") ||
            lower.contains("santander") ||
            lower.contains("nubank") ||
            lower.contains("itau") ||
            lower.contains("mercadopago") ||
            lower.contains("picpay") ||
            lower.contains("pagbank") ||
            lower.contains("pagseguro") ||
            lower.contains("intermedium") ||
            lower.contains("bancointer") ||
            lower.contains("c6bank") ||
            lower.contains("sicoob") ||
            lower.contains("sicredi") ||
            lower.contains("banrisul") ||
            lower.contains("safra") ||
            lower.contains("bancopan") ||
            lower.contains("daycoval") ||
            lower.contains("agibank") ||
            lower.contains("willbank") ||
            lower.contains("fintech") ||
            lower.contains("carteira") ||
            lower.contains(".invest") ||
            lower.contains(".wallet") ||
            lower.contains("crypto")
        ) {
            return true
        }

        return false
    }

    /**
     * Returns friendly name if known, or null.
     */
    fun getFriendlyBankName(packageName: String?): String? {
        if (packageName == null) return null
        val lower = packageName.lowercase()
        return when {
            lower.contains("caixa") || lower.contains("gabba") -> "Caixa Econômica Federal"
            lower.contains("nu.production") || lower.contains("nubank") -> "Nubank"
            lower.contains("itau") -> "Banco Itaú"
            lower.contains("bradesco") -> "Banco Bradesco"
            lower.contains("bb.android") || lower.contains("bancodobrasil") -> "Banco do Brasil"
            lower.contains("santander") -> "Santander"
            lower.contains("intermedium") || lower.contains("bancointer") -> "Banco Inter"
            lower.contains("c6bank") -> "C6 Bank"
            lower.contains("mercadopago") -> "Mercado Pago"
            lower == "com.mercadolibre" -> "Mercado Livre"
            lower == "com.shopee.br" -> "Shopee"
            lower.contains("picpay") -> "PicPay"
            lower.contains("pagseguro") || lower.contains("uol.ps") || lower.contains("pagbank") -> "PagBank"
            lower.contains("neon") -> "Neon"
            lower.contains("btg") -> "BTG Pactual"
            lower.contains("xp.investimentos") || lower.contains("rico") || lower.contains("clear") -> "XP / Rico"
            lower.contains("sicoob") -> "Sicoob"
            lower.contains("sicredi") -> "Sicredi"
            lower.contains("banrisul") -> "Banrisul"
            lower.contains("safra") -> "Safra"
            lower.contains("bancopan") -> "Banco Pan"
            lower.contains("daycoval") -> "Banco Daycoval"
            lower.contains("agibank") -> "Agibank"
            lower.contains("willbank") -> "Will Bank"
            else -> "Aplicativo Bancário"
        }
    }
}
