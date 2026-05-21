package app.quantcheck

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.KakaoSdk
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Base64
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.min

private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
private val jsonMediaType = "application/json".toMediaType()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KakaoSdk.init(this, BuildConfig.KAKAO_NATIVE_APP_KEY)
        setContent { QuantCheckApp() }
    }
}

@Composable
fun QuantCheckApp() {
    val context = LocalContext.current
    val session = remember { SessionStore(context) }
    val token by session.accessToken.collectAsState(initial = null)
    val api = remember(token) { QuantApi(BuildConfig.BASE_URL, token) }
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<AppScreen>(if (token == null) AppScreen.Login else AppScreen.Home) }
    val density = LocalDensity.current
    fun submitAuth(block: suspend () -> AuthResponse) {
        scope.launch {
            runCatching {
                val auth = block()
                session.save(auth.tokens.accessToken, auth.tokens.refreshToken)
                screen = AppScreen.Home
            }.onFailure { screen = AppScreen.LoginError(it.message ?: "로그인에 실패했습니다.") }
        }
    }

    CompositionLocalProvider(LocalDensity provides Density(density.density, min(density.fontScale, 1.05f))) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(background = Q.Background, surface = Q.Background)) {
            Surface(Modifier.fillMaxSize(), color = Q.Background) {
                when (val current = screen) {
                    AppScreen.Login -> LoginScreen(
                        onLogin = { email, password, signup ->
                            submitAuth { if (signup) api.signup(SignupRequest(email, password, "투자자")) else api.login(LoginRequest(email, password)) }
                        },
                        onForgotPassword = { screen = AppScreen.ForgotPassword },
                        onGoogleLogin = {
                            submitAuth {
                                val credential = requestGoogleCredential(context)
                                api.googleLogin(GoogleLoginRequest(credential.idToken, credential.nonce))
                            }
                        },
                        onKakaoLogin = {
                            submitAuth {
                                val accessToken = requestKakaoAccessToken(context)
                                api.kakaoLogin(KakaoLoginRequest(accessToken))
                            }
                        },
                    )
                    is AppScreen.LoginError -> LoginScreen(
                        error = current.message,
                        onLogin = { email, password, signup ->
                            submitAuth {
                                if (signup) api.signup(SignupRequest(email, password, "투자자")) else api.login(LoginRequest(email, password))
                            }
                        },
                        onForgotPassword = { screen = AppScreen.ForgotPassword },
                        onGoogleLogin = {
                            submitAuth {
                                val credential = requestGoogleCredential(context)
                                api.googleLogin(GoogleLoginRequest(credential.idToken, credential.nonce))
                            }
                        },
                        onKakaoLogin = {
                            submitAuth {
                                val accessToken = requestKakaoAccessToken(context)
                                api.kakaoLogin(KakaoLoginRequest(accessToken))
                            }
                        },
                    )
                    is AppScreen.LoginNotice -> LoginScreen(
                        notice = current.message,
                        onLogin = { email, password, signup ->
                            submitAuth {
                                if (signup) api.signup(SignupRequest(email, password, "투자자")) else api.login(LoginRequest(email, password))
                            }
                        },
                        onForgotPassword = { screen = AppScreen.ForgotPassword },
                        onGoogleLogin = {
                            submitAuth {
                                val credential = requestGoogleCredential(context)
                                api.googleLogin(GoogleLoginRequest(credential.idToken, credential.nonce))
                            }
                        },
                        onKakaoLogin = {
                            submitAuth {
                                val accessToken = requestKakaoAccessToken(context)
                                api.kakaoLogin(KakaoLoginRequest(accessToken))
                            }
                        },
                    )
                AppScreen.Home -> StrategyHomeScreen(
                    api = api,
                    onNewStrategy = { screen = AppScreen.Wizard(WizardDraft()) },
                    onOpenResult = { jobId -> screen = AppScreen.Result(jobId) },
                    onHistory = { screen = AppScreen.History },
                    onLearn = { screen = AppScreen.Learning },
                    onSettings = { screen = AppScreen.Settings },
                )
                AppScreen.History -> HistoryScreen(
                    api = api,
                    onHome = { screen = AppScreen.Home },
                    onOpenResult = { jobId -> screen = AppScreen.Result(jobId) },
                    onLearn = { screen = AppScreen.Learning },
                    onSettings = { screen = AppScreen.Settings },
                )
                AppScreen.Learning -> LearningScreen(
                    onHome = { screen = AppScreen.Home },
                    onHistory = { screen = AppScreen.History },
                    onSettings = { screen = AppScreen.Settings },
                )
                AppScreen.Settings -> SettingsScreen(
                    api = api,
                    onHome = { screen = AppScreen.Home },
                    onHistory = { screen = AppScreen.History },
                    onLearn = { screen = AppScreen.Learning },
                    onLogout = {
                        scope.launch {
                            runCatching {
                                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                            }
                            session.clear()
                            screen = AppScreen.Login
                        }
                    },
                    onAccountDeleted = {
                        scope.launch {
                            session.clear()
                            screen = AppScreen.Login
                        }
                    },
                )
                    AppScreen.ForgotPassword -> ForgotPasswordScreen(
                        api = api,
                        onBack = { screen = AppScreen.Login },
                        onDone = { screen = AppScreen.LoginNotice(it) },
                    )
                    is AppScreen.Wizard -> StrategyWizardScreen(
                        api = api,
                        draft = current.draft,
                        onBack = { screen = AppScreen.Home },
                        onDraft = { screen = AppScreen.Wizard(it) },
                        onRun = { strategyId, name, draft ->
                            screen = AppScreen.Progress(strategyId, name, draft)
                        },
                    )
                    is AppScreen.Progress -> ProgressScreen(
                        api = api,
                        strategyId = current.strategyId,
                        strategyName = current.strategyName,
                        draft = current.draft,
                        onDone = { screen = AppScreen.Result(it) },
                        onCancel = { screen = AppScreen.Home },
                    )
                    is AppScreen.Result -> ResultScreen(
                        api = api,
                        jobId = current.jobId,
                        onBack = { screen = AppScreen.Home },
                    )
                }
            }
        }
    }
}

sealed interface AppScreen {
    data object Login : AppScreen
    data class LoginError(val message: String) : AppScreen
    data class LoginNotice(val message: String) : AppScreen
    data object ForgotPassword : AppScreen
    data object Home : AppScreen
    data object History : AppScreen
    data object Learning : AppScreen
    data object Settings : AppScreen
    data class Wizard(val draft: WizardDraft) : AppScreen
    data class Progress(val strategyId: String, val strategyName: String, val draft: WizardDraft) : AppScreen
    data class Result(val jobId: String) : AppScreen
}

data class WizardDraft(
    val step: Int = 1,
    val symbol: String = "AAPL",
    val type: String = "MA_CROSS",
    val shortMa: Int = 20,
    val longMa: Int = 60,
    val start: String = "2020-01-01",
    val end: String = "2025-12-31",
    val capital: String = "10000",
) {
    val name: String get() = "$symbol 골든크로스"
    val params: Map<String, Double>
        get() = when (type) {
            "MOMENTUM" -> mapOf("lookback_days" to 120.0, "threshold" to 0.0)
            "VOLATILITY_BREAKOUT" -> mapOf("k" to 0.5)
            else -> mapOf("short_ma" to shortMa.toDouble(), "long_ma" to longMa.toDouble())
        }
}

object Q {
    val Primary = Color(0xFF1A1A1A)
    val Secondary = Color(0xFF6B6B6B)
    val Tertiary = Color(0xFFA0A0A0)
    val Background = Color.White
    val Surface = Color(0xFFF8F8F6)
    val Border = Color(0x1A000000)
    val Success = Color(0xFF1D9E75)
    val Danger = Color(0xFFD85A30)
    val Info = Color(0xFF378ADD)
    val Warning = Color(0xFFBFA517)
}

class SessionStore(private val context: Context) {
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "quantcheck_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }
    private val _accessToken = MutableStateFlow(prefs.getString("access_token", null))
    val accessToken: StateFlow<String?> = _accessToken

    suspend fun save(accessToken: String, refreshToken: String) {
        prefs.edit().putString("access_token", accessToken).putString("refresh_token", refreshToken).apply()
        _accessToken.value = accessToken
    }

    suspend fun clear() {
        prefs.edit().clear().apply()
        _accessToken.value = null
    }
}

class QuantApi(private val baseUrl: String, private val token: String?) {
    private val client = OkHttpClient()

    suspend fun login(request: LoginRequest): AuthResponse =
        post("auth/login", json.encodeToString(request)).decode()

    suspend fun signup(request: SignupRequest): AuthResponse =
        post("auth/signup", json.encodeToString(request)).decode()

    suspend fun googleLogin(request: GoogleLoginRequest): AuthResponse =
        post("auth/google", json.encodeToString(request)).decode()

    suspend fun kakaoLogin(request: KakaoLoginRequest): AuthResponse =
        post("auth/kakao", json.encodeToString(request)).decode()

    suspend fun requestPasswordReset(request: PasswordResetRequest): MessageResponse =
        post("auth/password-reset/request", json.encodeToString(request)).decode()

    suspend fun confirmPasswordReset(request: PasswordResetConfirmRequest): MessageResponse =
        post("auth/password-reset/confirm", json.encodeToString(request)).decode()

    suspend fun strategies(): PageResponse<StrategyDto> =
        get("strategies").decode()

    suspend fun backtests(): PageResponse<BacktestHistoryItemDto> =
        get("backtests?size=50").decode()

    suspend fun me(): UserDto =
        get("auth/me").decode()

    suspend fun searchSymbols(query: String): SearchResponse<SymbolDto> =
        get("symbols?q=$query&limit=10").decode()

    suspend fun createStrategy(request: CreateStrategyRequest): StrategyDto =
        post("strategies", json.encodeToString(request)).decode()

    suspend fun deleteStrategy(id: String) {
        delete("strategies/$id")
    }

    suspend fun deleteBacktest(id: String) {
        delete("backtests/$id")
    }

    suspend fun deleteAccount(request: DeleteAccountRequest) {
        delete("auth/me", json.encodeToString(request))
    }

    suspend fun runBacktest(request: BacktestRequest): BacktestAcceptedDto =
        post("backtests", json.encodeToString(request)).decode()

    suspend fun status(jobId: String): JobStatusDto =
        get("backtests/$jobId/status").decode()

    suspend fun detail(jobId: String): BacktestDetailDto =
        get("backtests/$jobId").decode()

    suspend fun timeseries(jobId: String): TimeseriesDto =
        get("backtests/$jobId/timeseries").decode()

    suspend fun walkForward(jobId: String): WalkForwardDto =
        get("backtests/$jobId/walkforward").decode()

    suspend fun monteCarlo(jobId: String): MonteCarloDto =
        get("backtests/$jobId/montecarlo").decode()

    suspend fun trades(jobId: String): TradesPageDto =
        get("backtests/$jobId/trades").decode()

    private inline fun <reified T> String.decode(): T = json.decodeFromString(this)

    private suspend fun get(path: String): String = execute(Request.Builder().url(url(path)).get())

    private suspend fun post(path: String, body: String): String =
        execute(Request.Builder().url(url(path)).post(body.toRequestBody(jsonMediaType)))

    private suspend fun delete(path: String, body: String? = null): String =
        execute(
            body
                ?.let { Request.Builder().url(url(path)).delete(it.toRequestBody(jsonMediaType)) }
                ?: Request.Builder().url(url(path)).delete(),
        )

    private suspend fun execute(builder: Request.Builder): String = withContext(Dispatchers.IO) {
        token?.let { builder.header("Authorization", "Bearer $it") }
        client.newCall(builder.build()).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) throw IOException(readableError(body, response.code))
            body
        }
    }

    private fun url(path: String): String = baseUrl.trimEnd('/') + "/" + path.trimStart('/')

    private fun readableError(body: String, code: Int): String {
        if (body.isBlank()) return "HTTP $code"
        return runCatching { json.decodeFromString<ErrorResponse>(body).error.message }.getOrElse { body }
    }
}

@Serializable data class SignupRequest(val email: String, val password: String, val nickname: String)
@Serializable data class LoginRequest(val email: String, val password: String)
@Serializable data class GoogleLoginRequest(@SerialName("id_token") val idToken: String, val nonce: String)
@Serializable data class KakaoLoginRequest(@SerialName("access_token") val accessToken: String)
@Serializable data class PasswordResetRequest(val email: String)
@Serializable data class PasswordResetConfirmRequest(val email: String, val code: String, @SerialName("new_password") val newPassword: String)
@Serializable data class MessageResponse(val message: String)
@Serializable data class AuthResponse(val user: UserDto, val tokens: TokensDto)
@Serializable data class ErrorResponse(val error: ErrorBody)
@Serializable data class ErrorBody(val code: String, val message: String)
@Serializable data class DeleteAccountRequest(val password: String? = null)
@Serializable data class TokensDto(@SerialName("access_token") val accessToken: String, @SerialName("refresh_token") val refreshToken: String, @SerialName("access_expires_in") val accessExpiresIn: Long)
@Serializable data class UserDto(val id: String, val email: String, val nickname: String, @SerialName("auth_provider") val authProvider: String = "EMAIL")
@Serializable data class SearchResponse<T>(val items: List<T>, val total: Int)
@Serializable data class PageResponse<T>(val items: List<T>, val page: Int, val size: Int, val total: Int)
@Serializable data class SymbolDto(val ticker: String, val name: String, val exchange: String, val sector: String? = null)
@Serializable data class LastBacktestDto(@SerialName("job_id") val jobId: String, @SerialName("total_return") val totalReturn: Double? = null, @SerialName("executed_at") val executedAt: String? = null)
@Serializable data class StrategyDto(val id: String, val name: String, val symbol: String, val type: String, val params: Map<String, Double>, @SerialName("last_backtest") val lastBacktest: LastBacktestDto? = null)
@Serializable data class CreateStrategyRequest(val name: String, val symbol: String, val type: String, val params: Map<String, Double>)
@Serializable data class PeriodDto(val start: String, val end: String)
@Serializable data class BacktestOptionsDto(@SerialName("include_walk_forward") val includeWalkForward: Boolean = true, @SerialName("include_monte_carlo") val includeMonteCarlo: Boolean = true, @SerialName("monte_carlo_iterations") val monteCarloIterations: Int = 1000)
@Serializable data class BacktestRequest(@SerialName("strategy_id") val strategyId: String, val period: PeriodDto, @SerialName("initial_capital") val initialCapital: Double, val options: BacktestOptionsDto = BacktestOptionsDto())
@Serializable data class BacktestAcceptedDto(@SerialName("job_id") val jobId: String, val status: String)
@Serializable data class ProgressDto(val percent: Int, val stage: String, @SerialName("stage_label") val stageLabel: String, val message: String)
@Serializable data class JobStatusDto(@SerialName("job_id") val jobId: String, val status: String, val progress: ProgressDto? = null, @SerialName("result_url") val resultUrl: String? = null)
@Serializable data class BacktestHistoryItemDto(val id: String, val status: String, val strategy: StrategySnapshotDto, val period: PeriodDto, @SerialName("initial_capital") val initialCapital: Double, @SerialName("total_return") val totalReturn: Double? = null, val mdd: Double? = null, val sharpe: Double? = null, @SerialName("final_capital") val finalCapital: Double? = null, @SerialName("created_at") val createdAt: String, @SerialName("completed_at") val completedAt: String? = null, val error: ErrorBody? = null)
@Serializable data class BacktestDetailDto(val id: String, val status: String, val strategy: StrategySnapshotDto, val period: PeriodDto, @SerialName("initial_capital") val initialCapital: Double, val summary: SummaryDto, @SerialName("cost_breakdown") val costBreakdown: CostBreakdownDto, @SerialName("risk_metrics") val riskMetrics: RiskMetricsDto)
@Serializable data class StrategySnapshotDto(val id: String? = null, val name: String, val symbol: String, val type: String, val params: Map<String, Double>)
@Serializable data class SummaryDto(@SerialName("total_return") val totalReturn: Double, @SerialName("annualized_return") val annualizedReturn: Double, val mdd: Double, val sharpe: Double, @SerialName("volatility_annualized") val volatilityAnnualized: Double, @SerialName("win_rate") val winRate: Double, @SerialName("trade_count") val tradeCount: Int, @SerialName("final_capital") val finalCapital: Double)
@Serializable data class CostBreakdownDto(@SerialName("no_cost") val noCost: CostStageDto, @SerialName("fee_only") val feeOnly: CostStageDto, @SerialName("with_slippage") val withSlippage: CostStageDto, @SerialName("with_tax") val withTax: CostStageDto)
@Serializable data class CostStageDto(@SerialName("total_return") val totalReturn: Double, @SerialName("final_capital") val finalCapital: Double)
@Serializable data class RiskMetricsDto(val sortino: Double, val calmar: Double, @SerialName("var95_daily") val var95Daily: Double = 0.0, @SerialName("var99_daily") val var99Daily: Double = 0.0, val skewness: Double = 0.0, val kurtosis: Double = 0.0)
@Serializable data class TimeseriesDto(val dates: List<String>, @SerialName("cumulative_return") val cumulativeReturn: List<Double>, val drawdown: List<Double>, @SerialName("benchmark_cumulative_return") val benchmarkCumulativeReturn: List<Double>)
@Serializable data class WalkForwardDto(val windows: List<WalkForwardWindowDto>, val summary: WalkForwardSummaryDto)
@Serializable data class WalkForwardWindowDto(@SerialName("window_id") val windowId: Int, @SerialName("is_return") val isReturn: Double, @SerialName("oos_return") val oosReturn: Double)
@Serializable data class WalkForwardSummaryDto(@SerialName("avg_is_return") val avgIsReturn: Double, @SerialName("avg_oos_return") val avgOosReturn: Double, @SerialName("overfit_ratio") val overfitRatio: Double, val interpretation: String)
@Serializable data class MonteCarloDto(val iterations: Int, @SerialName("quantile_curves") val quantileCurves: MonteCarloCurvesDto, @SerialName("final_return_distribution") val finalReturnDistribution: MonteCarloDistributionDto)
@Serializable data class MonteCarloCurvesDto(val dates: List<String>, val p5: List<Double>, val p50: List<Double>, val p95: List<Double>)
@Serializable data class MonteCarloDistributionDto(val p5: Double, val p50: Double, val p95: Double)
@Serializable data class TradesPageDto(val items: List<TradeDto>, val page: Int, val size: Int, val total: Int)
@Serializable data class TradeDto(@SerialName("trade_id") val tradeId: Int, val side: String, val date: String, val price: Double, val shares: Double, val amount: Double, val fee: Double, val slippage: Double, val tax: Double, val signal: String? = null)

data class GoogleCredentialResult(val idToken: String, val nonce: String)

suspend fun requestGoogleCredential(context: Context): GoogleCredentialResult {
    val nonce = secureNonce()
    val signInOption = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
        .setNonce(nonce)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    return try {
        val result = CredentialManager.create(context).getCredential(context, request)
        val credential = result.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            GoogleCredentialResult(googleCredential.idToken, nonce)
        } else {
            throw IOException("지원하지 않는 Google 로그인 응답입니다.")
        }
    } catch (ex: GoogleIdTokenParsingException) {
        throw IOException("Google 로그인 응답을 읽을 수 없습니다.")
    } catch (ex: GetCredentialException) {
        throw IOException("Google 로그인이 취소되었거나 사용할 수 없습니다.")
    }
}

suspend fun requestKakaoAccessToken(context: Context): String = suspendCancellableCoroutine { continuation ->
    fun complete(token: OAuthToken?, error: Throwable?) {
        if (!continuation.isActive) return
        when {
            token != null -> continuation.resume(token.accessToken)
            error != null -> continuation.resumeWithException(IOException("Kakao 로그인이 취소되었거나 사용할 수 없습니다."))
            else -> continuation.resumeWithException(IOException("Kakao 로그인 응답을 확인할 수 없습니다."))
        }
    }

    val fallbackToAccountLogin: (Throwable) -> Unit = { error ->
        if (error is ClientError && error.reason == ClientErrorCause.Cancelled) {
            complete(null, error)
        } else {
            UserApiClient.instance.loginWithKakaoAccount(context) { token, accountError ->
                complete(token, accountError)
            }
        }
    }

    if (UserApiClient.instance.isKakaoTalkLoginAvailable(context)) {
        UserApiClient.instance.loginWithKakaoTalk(context) { token, error ->
            if (token != null) {
                complete(token, null)
            } else if (error != null) {
                fallbackToAccountLogin(error)
            } else {
                complete(null, null)
            }
        }
    } else {
        UserApiClient.instance.loginWithKakaoAccount(context) { token, error ->
            complete(token, error)
        }
    }
}

private fun secureNonce(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    error: String? = null,
    notice: String? = null,
    onLogin: (String, String, Boolean) -> Unit,
    onForgotPassword: () -> Unit,
    onGoogleLogin: () -> Unit,
    onKakaoLogin: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signupMode by remember { mutableStateOf(false) }
    var agreed by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current
    val legalBaseUrl = remember { BuildConfig.BASE_URL.trimEnd('/').removeSuffix("/api/v1") }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 880
    val topSpace = if (compactHeight) 40.dp else 108.dp
    val logoTitleSpace = if (compactHeight) 14.dp else 32.dp
    val formTopSpace = if (compactHeight) 24.dp else 64.dp
    val sectionSpace = if (compactHeight) 10.dp else 22.dp
    val bottomLinkSpace = if (compactHeight) 8.dp else 40.dp
    val logoSize = if (compactHeight) 50.dp else 58.dp
    val titleSize = if (compactHeight) 30.sp else 34.sp
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Spacer(Modifier.height(topSpace)) }
        item {
            Box(Modifier.size(logoSize).clip(RoundedCornerShape(18.dp)).background(Q.Primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ShowChart, null, tint = Q.Background)
            }
            Spacer(Modifier.height(logoTitleSpace))
            Text("QuantCheck", fontSize = titleSize, fontWeight = FontWeight.Bold, color = Q.Primary)
            Text("실거래 전, 전략을 검증하세요", fontSize = 16.sp, color = Q.Secondary)
            Spacer(Modifier.height(formTopSpace))
        }
        item {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("이메일") },
                modifier = Modifier.fillMaxWidth(),
                colors = inputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("비밀번호") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                colors = inputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
            )
            (error ?: localError)?.let {
                Spacer(Modifier.height(10.dp))
                Text(it.take(120), color = Q.Danger, fontSize = 12.sp)
            }
            notice?.let {
                Spacer(Modifier.height(10.dp))
                Text(it.take(120), color = Q.Success, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onForgotPassword) { Text("비밀번호 찾기", color = Q.Primary) }
            }
            if (signupMode) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = { agreed = it },
                        colors = CheckboxDefaults.colors(checkedColor = Q.Primary),
                    )
                    Column(Modifier.weight(1f)) {
                        Text("개인정보처리방침과 이용약관에 동의합니다.", color = Q.Secondary, fontSize = 13.sp)
                        Row {
                            Text("개인정보처리방침", color = Q.Primary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { uriHandler.openUri("$legalBaseUrl/legal/privacy") })
                            Text(" · ", color = Q.Tertiary, fontSize = 13.sp)
                            Text("이용약관", color = Q.Primary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { uriHandler.openUri("$legalBaseUrl/legal/terms") })
                        }
                    }
                }
            }
            PrimaryButton(if (signupMode) "가입하고 시작" else "로그인") {
                localError = null
                if (signupMode && !agreed) {
                    localError = "회원가입하려면 개인정보처리방침과 이용약관 동의가 필요합니다."
                } else {
                    onLogin(email, password, signupMode)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (signupMode) "이미 계정이 있나요?" else "처음이신가요?", color = Q.Secondary)
                TextButton(onClick = {
                    signupMode = !signupMode
                    localError = null
                    if (!signupMode) agreed = false
                }) {
                    Text(if (signupMode) "로그인" else "회원가입", color = Q.Primary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(sectionSpace))
            DividerLabel("또는 계속하기")
            Spacer(Modifier.height(sectionSpace))
            OutlineButton("Google로 계속하기") { onGoogleLogin() }
            Spacer(Modifier.height(10.dp))
            OutlineButton("카카오로 계속하기") { onKakaoLogin() }
            Spacer(Modifier.height(bottomLinkSpace))
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    api: QuantApi,
    onBack: () -> Unit,
    onDone: (String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var requested by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(Q.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Q.Primary) }
            Column(Modifier.weight(1f)) {
                Text("비밀번호 찾기", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                Text("이메일 인증 코드로 재설정", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.height(36.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("가입 이메일") },
            modifier = Modifier.fillMaxWidth(),
            colors = inputColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton(if (loading && !requested) "전송 중" else "인증 코드 받기") {
            if (loading) return@PrimaryButton
            scope.launch {
                loading = true
                error = null
                runCatching { api.requestPasswordReset(PasswordResetRequest(email.trim())) }
                    .onSuccess {
                        requested = true
                        message = it.message
                    }
                    .onFailure { error = it.message }
                loading = false
            }
        }
        if (requested) {
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.take(6) },
                label = { Text("인증 코드 6자리") },
                modifier = Modifier.fillMaxWidth(),
                colors = inputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("새 비밀번호") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                colors = inputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(if (loading) "변경 중" else "비밀번호 변경") {
                if (loading) return@PrimaryButton
                scope.launch {
                    loading = true
                    error = null
                    runCatching {
                        api.confirmPasswordReset(
                            PasswordResetConfirmRequest(
                                email = email.trim(),
                                code = code.trim(),
                                newPassword = newPassword,
                            ),
                        )
                    }.onSuccess {
                        onDone(it.message)
                    }.onFailure {
                        error = it.message
                    }
                    loading = false
                }
            }
        }
        message?.let {
            Spacer(Modifier.height(16.dp))
            NoticeCard(it, Q.Success)
        }
        error?.let {
            Spacer(Modifier.height(16.dp))
            NoticeCard(it, Q.Danger)
        }
        Spacer(Modifier.weight(1f))
        OutlineButton("로그인으로 돌아가기") { onBack() }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun StrategyHomeScreen(api: QuantApi, onNewStrategy: () -> Unit, onOpenResult: (String) -> Unit, onHistory: () -> Unit, onLearn: () -> Unit, onSettings: () -> Unit) {
    var strategies by remember { mutableStateOf<List<StrategyDto>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) {
        runCatching { strategies = api.strategies().items }
            .onFailure { error = it.message }
    }
    Scaffold(
        bottomBar = { BottomTabs(selectedIndex = 0, onStrategy = {}, onHistory = onHistory, onLearn = onLearn, onSettings = onSettings) },
        floatingActionButton = {
            Button(
                onClick = onNewStrategy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Q.Primary),
                modifier = Modifier.height(66.dp),
            ) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("새 전략", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = Q.Background,
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp)) {
            item { Spacer(Modifier.height(42.dp)) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("내 전략", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                        Text("${strategies.size} strategies · last run 2d ago", fontFamily = FontFamily.Monospace, color = Q.Tertiary)
                    }
                    IconButton(onClick = {}) { Icon(Icons.Outlined.Search, null, tint = Q.Primary, modifier = Modifier.size(34.dp)) }
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Q.Surface), contentAlignment = Alignment.Center) {
                        Text("K", fontWeight = FontWeight.Bold, color = Q.Secondary)
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
            if (error != null) item { NoticeCard(error ?: "", Q.Danger) }
            if (strategies.isEmpty() && error == null) {
                item {
                    EmptyState(onNewStrategy)
                }
            } else {
                items(strategies) { strategy ->
                    StrategyCard(
                        strategy = strategy,
                        onOpenResult = onOpenResult,
                        onDelete = {
                            scope.launch {
                                runCatching {
                                    api.deleteStrategy(strategy.id)
                                    reload++
                                }.onFailure { error = it.message }
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
                item {
                    Surface(
                        Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border),
                        color = Q.Background,
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("여러 전략을 나란히 비교", color = Q.Secondary, modifier = Modifier.weight(1f))
                            Text("비교 모드 →", color = Q.Primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StrategyCard(strategy: StrategyDto, onOpenResult: (String) -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { strategy.lastBacktest?.jobId?.let(onOpenResult) },
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border),
        color = Q.Background,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(strategy.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                    Text("${strategyLabel(strategy)} · ${strategy.symbol}", color = Q.Secondary, fontFamily = FontFamily.Monospace)
                }
                val r = strategy.lastBacktest?.totalReturn
                Text(r?.pct() ?: "미실행", color = if ((r ?: 0.0) >= 0) Q.Success else Q.Danger, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.height(12.dp))
            Hairline()
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (strategy.lastBacktest == null) "백테스트를 한 번도 실행하지 않았습니다." else "Sharpe · MDD · 비용 분석 보기 →",
                    color = Q.Secondary,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDelete) { Text("삭제", color = Q.Danger, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun HistoryScreen(api: QuantApi, onHome: () -> Unit, onOpenResult: (String) -> Unit, onLearn: () -> Unit, onSettings: () -> Unit) {
    var history by remember { mutableStateOf<List<BacktestHistoryItemDto>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) {
        runCatching { history = api.backtests().items }
            .onFailure { error = it.message }
    }
    Scaffold(
        bottomBar = { BottomTabs(selectedIndex = 1, onStrategy = onHome, onHistory = {}, onLearn = onLearn, onSettings = onSettings) },
        containerColor = Q.Background,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 42.dp, bottom = 24.dp),
        ) {
            item {
                Text("기록", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                Text("${history.size} backtests · Cloud Run", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(24.dp))
            }
            error?.let {
                item {
                    NoticeCard(it, Q.Danger)
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (history.isEmpty() && error == null) {
                item {
                    Box(Modifier.fillMaxWidth().height(420.dp), contentAlignment = Alignment.Center) {
                        Text("아직 실행한 백테스트가 없습니다.", color = Q.Secondary)
                    }
                }
            } else {
                items(history) { item ->
                    HistoryCard(
                        item = item,
                        onOpen = { if (item.status == "COMPLETED") onOpenResult(item.id) },
                        onDelete = {
                            scope.launch {
                                runCatching {
                                    api.deleteBacktest(item.id)
                                    reload++
                                }.onFailure { error = it.message }
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun HistoryCard(item: BacktestHistoryItemDto, onOpen: () -> Unit, onDelete: () -> Unit) {
    val returnColor = when {
        item.totalReturn == null -> Q.Tertiary
        item.totalReturn >= 0.0 -> Q.Success
        else -> Q.Danger
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(enabled = item.status == "COMPLETED") { onOpen() },
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border),
        color = Q.Background,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(item.strategy.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                    Text("${item.strategy.symbol} · ${item.period.start}~${item.period.end}", color = Q.Secondary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                }
                Text(item.totalReturn?.pct() ?: item.status, color = returnColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.height(12.dp))
            Hairline()
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (item.status) {
                        "COMPLETED" -> "Sharpe ${"%.2f".format(item.sharpe ?: 0.0)} · MDD ${(item.mdd ?: 0.0).pct()}"
                        "FAILED" -> item.error?.message ?: "실패"
                        else -> "상태 ${item.status}"
                    },
                    color = if (item.status == "FAILED") Q.Danger else Q.Secondary,
                    modifier = Modifier.weight(1f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                )
                TextButton(onClick = onDelete) { Text("삭제", color = Q.Danger, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun SettingsScreen(api: QuantApi, onHome: () -> Unit, onHistory: () -> Unit, onLearn: () -> Unit, onLogout: () -> Unit, onAccountDeleted: () -> Unit) {
    var user by remember { mutableStateOf<UserDto?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val requiresPassword = user?.authProvider == "EMAIL"
    val legalBaseUrl = remember { BuildConfig.BASE_URL.trimEnd('/').removeSuffix("/api/v1") }
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(Unit) {
        runCatching { user = api.me() }.onFailure { error = it.message }
    }
    Scaffold(
        bottomBar = { BottomTabs(selectedIndex = 3, onStrategy = onHome, onHistory = onHistory, onLearn = onLearn, onSettings = {}) },
        containerColor = Q.Background,
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 42.dp, bottom = 24.dp),
        ) {
            item {
                Text("설정", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                Text("계정과 앱 연결 상태", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(24.dp))
                error?.let {
                    NoticeCard(it, Q.Danger)
                    Spacer(Modifier.height(14.dp))
                }
                ChartCard {
                    Text("API 연결", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    Text("Cloud Run 백엔드 사용 중", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(BuildConfig.BASE_URL, color = Q.Secondary, fontSize = 13.sp)
                }
                Spacer(Modifier.height(14.dp))
                ChartCard {
                    Text("정책 문서", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    Text("개인정보처리방침 / 이용약관", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "$legalBaseUrl/legal/privacy",
                        color = Q.Primary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { uriHandler.openUri("$legalBaseUrl/legal/privacy") },
                    )
                    Text(
                        "$legalBaseUrl/legal/terms",
                        color = Q.Primary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { uriHandler.openUri("$legalBaseUrl/legal/terms") },
                    )
                }
                Spacer(Modifier.height(14.dp))
                ChartCard {
                    Text("계정", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    Text(user?.nickname ?: "로그인 상태", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(user?.email ?: "계정 정보를 불러오는 중입니다.", color = Q.Secondary)
                }
                Spacer(Modifier.height(24.dp))
                OutlineButton("로그아웃") { onLogout() }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { showDelete = !showDelete }, modifier = Modifier.fillMaxWidth()) {
                    Text("회원 탈퇴", color = Q.Danger, fontWeight = FontWeight.Bold)
                }
                if (showDelete) {
                    Spacer(Modifier.height(12.dp))
                    if (requiresPassword) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("비밀번호 확인") },
                            modifier = Modifier.fillMaxWidth(),
                            visualTransformation = PasswordVisualTransformation(),
                            colors = inputColors(),
                            singleLine = true,
                        )
                    } else {
                        NoticeCard("${user?.authProvider ?: "소셜"} 로그인 계정은 현재 로그인 상태를 확인해 탈퇴합니다.", Q.Warning)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    api.deleteAccount(DeleteAccountRequest(if (requiresPassword) password else null))
                                    onAccountDeleted()
                                }.onFailure { error = it.message }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Q.Danger),
                    ) {
                        Text("계정과 모든 데이터 삭제", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun StrategyWizardScreen(api: QuantApi, draft: WizardDraft, onBack: () -> Unit, onDraft: (WizardDraft) -> Unit, onRun: (String, String, WizardDraft) -> Unit) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Q.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 12.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = if (draft.step == 1) onBack else ({ onDraft(draft.copy(step = draft.step - 1)) })) {
                Icon(Icons.Outlined.ArrowBack, null, tint = Q.Primary)
            }
            Column(Modifier.weight(1f)) {
                Text("새 전략 만들기", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Step ${draft.step} of 4 · ${listOf("종목", "전략", "파라미터", "실행")[draft.step - 1]}", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            }
            TextButton(onClick = onBack) { Text("건너뛰기", color = Q.Primary, fontWeight = FontWeight.Bold) }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Q.Border)) {
            Box(Modifier.fillMaxWidth(draft.step / 4f).fillMaxHeight().background(Q.Primary))
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 12.dp),
        ) {
            item {
                when (draft.step) {
                    1 -> SymbolStep(draft, onDraft)
                    2 -> TypeStep(draft, onDraft)
                    3 -> ParameterStep(draft, onDraft)
                    else -> PeriodStep(draft, onDraft)
                }
                error?.let {
                    Spacer(Modifier.height(16.dp))
                    NoticeCard(it.take(160), Q.Danger)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineButton("이전", Modifier.weight(0.42f)) {
                if (draft.step == 1) onBack() else onDraft(draft.copy(step = draft.step - 1))
            }
            PrimaryButton(if (draft.step == 4) "백테스트 실행" else "다음", Modifier.weight(0.58f)) {
                if (draft.step < 4) {
                    onDraft(draft.copy(step = draft.step + 1))
                } else {
                    scope.launch {
                        runCatching {
                            val strategy = api.createStrategy(CreateStrategyRequest(draft.name, draft.symbol, draft.type, draft.params))
                            onRun(strategy.id, strategy.name, draft)
                        }.onFailure { error = it.message ?: "전략 생성에 실패했습니다." }
                    }
                }
            }
        }
    }
}

@Composable
fun SymbolStep(draft: WizardDraft, onDraft: (WizardDraft) -> Unit) {
    Text("종목을 선택합니다", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("미국 주식/ETF 일봉 데이터로 백테스트합니다.", color = Q.Secondary, fontSize = 16.sp)
    Spacer(Modifier.height(28.dp))
    OutlinedTextField(value = draft.symbol, onValueChange = { onDraft(draft.copy(symbol = it.uppercase())) }, label = { Text("티커") }, colors = inputColors(), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(16.dp))
    listOf("AAPL · Apple Inc.", "SPY · S&P 500 ETF", "QQQ · Nasdaq 100 ETF").forEach {
        Surface(Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border)) {
            Text(it, Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TypeStep(draft: WizardDraft, onDraft: (WizardDraft) -> Unit) {
    Text("전략 타입을 고릅니다", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("MVP는 단일 자산 전략부터 검증합니다.", color = Q.Secondary, fontSize = 16.sp)
    Spacer(Modifier.height(28.dp))
    listOf(
        "MA_CROSS" to "이동평균 크로스",
        "MOMENTUM" to "모멘텀",
        "VOLATILITY_BREAKOUT" to "변동성 돌파",
    ).forEach { (type, label) ->
        Surface(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onDraft(draft.copy(type = type)) },
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, if (draft.type == type) Q.Primary else Q.Border),
            color = if (draft.type == type) Q.Surface else Q.Background,
        ) {
            Text(label, Modifier.padding(18.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ParameterStep(draft: WizardDraft, onDraft: (WizardDraft) -> Unit) {
    Text("이동평균을 설정합니다", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("단기선이 장기선을 위로 돌파할 때 매수, 반대일 때 매도.", color = Q.Secondary, fontSize = 16.sp)
    Spacer(Modifier.height(32.dp))
    ParameterSlider("단기 이동평균", "5 ~ 50 일", draft.shortMa, 5f..50f) { onDraft(draft.copy(shortMa = it)) }
    Spacer(Modifier.height(24.dp))
    ParameterSlider("장기 이동평균", "20 ~ 200 일", draft.longMa, 20f..200f) { onDraft(draft.copy(longMa = it.coerceAtLeast(draft.shortMa + 1))) }
    Spacer(Modifier.height(26.dp))
    ChartCard {
        Text("PREVIEW · ${draft.symbol} 1Y", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(12.dp))
        DualLineChart(primary = sampleUpLine(), secondary = sampleSmoothLine(), modifier = Modifier.fillMaxWidth().height(130.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
            Text("MA(${draft.shortMa})", color = Q.Secondary, fontFamily = FontFamily.Monospace)
            Text("MA(${draft.longMa})", color = Q.Secondary, fontFamily = FontFamily.Monospace)
            Text("골든크로스", color = Q.Secondary)
        }
    }
    Spacer(Modifier.height(22.dp))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Q.Surface).padding(16.dp)) {
        Text("${draft.shortMa}일/${draft.longMa}일은 대부분의 미국주에서 표준값입니다. 단기선이 너무 짧으면 노이즈에 흔들립니다.", color = Q.Secondary, fontSize = 16.sp)
    }
    Spacer(Modifier.height(28.dp))
    Text("기본값 20 / 60 으로 추천", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 18.sp)
}

@Composable
fun ParameterSlider(label: String, range: String, value: Int, bounds: ClosedFloatingPointRange<Float>, onValue: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(range, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(70.dp).height(52.dp).border(1.dp, Q.Border, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Text("$value", fontFamily = FontFamily.Monospace, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { onValue(it.toInt()) },
        valueRange = bounds,
        colors = SliderDefaults.colors(
            thumbColor = Q.Primary,
            activeTrackColor = Q.Primary,
            inactiveTrackColor = Q.Border,
            activeTickColor = Q.Primary,
            inactiveTickColor = Q.Tertiary,
        ),
    )
}

@Composable
fun PeriodStep(draft: WizardDraft, onDraft: (WizardDraft) -> Unit) {
    Text("기간과 초기 자본", fontSize = 28.sp, fontWeight = FontWeight.Bold)
    Text("결과에는 거래비용, 리스크, 신뢰도 검증이 함께 계산됩니다.", color = Q.Secondary, fontSize = 16.sp)
    Spacer(Modifier.height(28.dp))
    OutlinedTextField(value = draft.start, onValueChange = { onDraft(draft.copy(start = it)) }, label = { Text("시작일") }, colors = inputColors(), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = draft.end, onValueChange = { onDraft(draft.copy(end = it)) }, label = { Text("종료일") }, colors = inputColors(), modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = draft.capital, onValueChange = { onDraft(draft.copy(capital = it)) }, label = { Text("초기 자본") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = inputColors(), modifier = Modifier.fillMaxWidth())
}

@Composable
fun ProgressScreen(api: QuantApi, strategyId: String, strategyName: String, draft: WizardDraft, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var jobId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(ProgressDto(0, "PENDING", "준비", "백테스트 요청 중")) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(strategyId) {
        runCatching {
            val accepted = api.runBacktest(BacktestRequest(strategyId, PeriodDto(draft.start, draft.end), draft.capital.toDoubleOrNull() ?: 10000.0))
            jobId = accepted.jobId
            while (true) {
                delay(1000)
                val status = api.status(accepted.jobId)
                status.progress?.let { progress = it }
                if (status.status == "COMPLETED") {
                    onDone(accepted.jobId)
                    break
                }
                if (status.status == "FAILED") throw IOException("백테스트가 실패했습니다.")
            }
        }.onFailure { error = it.message }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(38.dp))
        Text("백테스트 실행 중", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(strategyName, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(96.dp))
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { progress.percent / 100f }, modifier = Modifier.size(178.dp), color = Q.Primary, strokeWidth = 6.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${progress.percent}%", fontSize = 44.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("~ 30s remaining", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.height(42.dp))
        Text("1,259 거래일 · 거래비용 · Walk-forward · Monte Carlo\n네 가지 검증을 한 번에 돌리는 중입니다.", color = Q.Secondary, textAlign = TextAlign.Center, fontSize = 17.sp)
        Spacer(Modifier.height(38.dp))
        ProgressRow("데이터 로딩", progress.percent >= 25, "1,259 / 1,259 일")
        ProgressRow("시뮬레이션 실행", progress.percent in 26..70, "595 / 1,259 거래일")
        ProgressRow("리스크 지표 계산", progress.percent in 71..87, "Sharpe · MDD · Sortino")
        ProgressRow("Monte Carlo 시뮬레이션", progress.percent >= 88, "1,000 paths")
        error?.let { NoticeCard(it, Q.Danger) }
        Spacer(Modifier.weight(1f))
        OutlineButton("취소", Modifier.fillMaxWidth()) { onCancel() }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ProgressRow(title: String, active: Boolean, detail: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(8.dp)).background(if (active) Q.Surface else Q.Background).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp).border(1.dp, if (active) Q.Success else Q.Tertiary, CircleShape))
        Spacer(Modifier.width(14.dp))
        Text(title, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) Q.Primary else Q.Tertiary, modifier = Modifier.weight(1f))
        Text(detail, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
    }
}

@Composable
fun ResultScreen(api: QuantApi, jobId: String, onBack: () -> Unit) {
    var detail by remember { mutableStateOf<BacktestDetailDto?>(null) }
    var ts by remember { mutableStateOf<TimeseriesDto?>(null) }
    var wf by remember { mutableStateOf<WalkForwardDto?>(null) }
    var mc by remember { mutableStateOf<MonteCarloDto?>(null) }
    var trades by remember { mutableStateOf<TradesPageDto?>(null) }
    var tab by remember { mutableStateOf(0) }
    var reliabilityTab by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(jobId) {
        runCatching {
            detail = api.detail(jobId)
            ts = api.timeseries(jobId)
            wf = api.walkForward(jobId)
            mc = api.monteCarlo(jobId)
            trades = api.trades(jobId)
        }.onFailure { error = it.message }
    }
    val d = detail
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Q.Primary)
                error?.let { Text(it, color = Q.Danger, modifier = Modifier.padding(24.dp)) }
            }
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Q.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ResultHeader(d, onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("기본", "비용", "리스크", "신뢰도", "거래").forEachIndexed { i, label ->
                Text(label, modifier = Modifier.clickable { tab = i }.padding(vertical = 18.dp), color = if (tab == i) Q.Primary else Q.Secondary, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 18.sp)
            }
        }
        Hairline()
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
        ) {
            item {
                when (tab) {
                    0 -> BasicResultTab(d, ts)
                    1 -> CostTab(d)
                    2 -> RiskTab(d)
                    3 -> ReliabilityTab(wf, mc, reliabilityTab) { reliabilityTab = it }
                    else -> TradesTab(trades)
                }
            }
        }
    }
}

@Composable
fun ResultHeader(d: BacktestDetailDto, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 10.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Q.Primary) }
        Column(Modifier.weight(1f)) {
            Text(d.strategy.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${d.period.start} - ${d.period.end} · MA\n20/60", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        }
        IconButton(onClick = {}) { Icon(Icons.Outlined.BookmarkBorder, null, tint = Q.Primary) }
        IconButton(onClick = {}) { Icon(Icons.Outlined.MoreVert, null, tint = Q.Primary) }
    }
}

@Composable
fun BasicResultTab(d: BacktestDetailDto, ts: TimeseriesDto?) {
    Text("최종 수익률 · NET", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(d.summary.totalReturn.pct(), color = Q.Success, fontSize = 44.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text("VS BUY & HOLD", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            Text("+30.8%p", color = Q.Success, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
    }
    Text("${money(d.initialCapital)} → ${money(d.summary.finalCapital)} · ${money(d.summary.finalCapital - d.initialCapital)}", color = Q.Secondary, fontFamily = FontFamily.Monospace)
    Spacer(Modifier.height(22.dp))
    ChartCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("누적 수익률 · cumulative", color = Q.Secondary, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            Text("5Y", Modifier.clip(CircleShape).background(Q.Primary).padding(horizontal = 12.dp, vertical = 6.dp), color = Q.Background)
        }
        DualLineChart(primary = ts?.cumulativeReturn ?: sampleUpLine(), secondary = ts?.benchmarkCumulativeReturn ?: sampleSmoothLine(), modifier = Modifier.fillMaxWidth().height(230.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        Text("━ 전략 ${d.summary.totalReturn.pct()}    --- B&H +102.0%", fontFamily = FontFamily.Monospace, color = Q.Secondary)
    }
    Spacer(Modifier.height(14.dp))
    ChartCard {
        Row { Text("낙폭 · drawdown", color = Q.Secondary, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)); Text("worst ${d.summary.mdd.pct()}", color = Q.Danger, fontFamily = FontFamily.Monospace) }
        LineChart(values = ts?.drawdown ?: sampleDrawdown(), color = Q.Danger, modifier = Modifier.fillMaxWidth().height(120.dp))
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricTile("MDD", d.summary.mdd.pct(), "2022.06", Q.Danger, Modifier.weight(1f))
        MetricTile("SHARPE", "%.2f".format(d.summary.sharpe), "risk-free 4.2%", Q.Primary, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricTile("변동성 (연환산)", d.summary.volatilityAnnualized.pct(), "vs B&H 24.1%", Q.Primary, Modifier.weight(1f))
        MetricTile("승률", d.summary.winRate.pctNoSign(), "${d.summary.tradeCount} trades", Q.Primary, Modifier.weight(1f))
    }
}

@Composable
fun CostTab(d: BacktestDetailDto) {
    val no = d.costBreakdown.noCost.totalReturn
    val net = d.costBreakdown.withTax.totalReturn
    Text("비용 반영 후 차감", color = Q.Tertiary)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text((net - no).pctPoint(), color = Q.Danger, fontSize = 42.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.width(18.dp))
        Text("${no.pct()} → ${net.pct()}", color = Q.Secondary, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
    }
    Text("백테스트는 비용을 점진적으로 반영해 실거래 환경에 가깝게 맞춥니다.", color = Q.Secondary, fontSize = 16.sp)
    Spacer(Modifier.height(26.dp))
    ChartCard {
        CostRow("01", "비용 미반영", d.costBreakdown.noCost.totalReturn, no)
        CostRow("02", "+ 수수료 0.10%", d.costBreakdown.feeOnly.totalReturn, no)
        CostRow("03", "+ 슬리피지 0.05%", d.costBreakdown.withSlippage.totalReturn, no)
        CostRow("04", "+ 양도세 22%", d.costBreakdown.withTax.totalReturn, no, final = true)
    }
    Spacer(Modifier.height(18.dp))
    NoticeCard("실거래는 4단계에 가깝습니다. 백테스트 수익률을 ${(no - net).pctPoint()} 깎아서 해석하세요.", Q.Warning)
}

@Composable
fun CostRow(index: String, title: String, value: Double, maxValue: Double, final: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row {
            Text(index, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.width(10.dp))
            Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(value.pct(), color = if (final) Q.Primary else Q.Success, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(4.dp)).background(Q.Surface)) {
            Box(Modifier.fillMaxWidth((value / maxValue).coerceIn(0.0, 1.0).toFloat()).fillMaxHeight().background(if (final) Q.Primary else Q.Success))
        }
        Hairline()
    }
}

@Composable
fun RiskTab(d: BacktestDetailDto) {
    Text("확장 리스크 지표", color = Q.Tertiary)
    Text("기본 탭에서 다루지 않는 하방·테일 리스크 지표입니다.", color = Q.Secondary, fontSize = 17.sp)
    Spacer(Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("SORTINO", "%.2f".format(d.riskMetrics.sortino), "Sharpe %.2f 대비".format(d.summary.sharpe), Q.Success, Modifier.weight(1f))
        MetricCard("CALMAR", "%.2f".format(d.riskMetrics.calmar), "CAGR / |MDD|", Q.Primary, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("VAR 95% · 1D", d.riskMetrics.var95Daily.pct(), "95% 확률 1일 손실 한계", Q.Danger, Modifier.weight(1f))
        MetricCard("VAR 99% · 1D", d.riskMetrics.var99Daily.pct(), "99% 확률 1일 손실 한계", Q.Danger, Modifier.weight(1f))
    }
    Spacer(Modifier.height(28.dp))
    ChartCard {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("평균\n+0.08%", fontFamily = FontFamily.Monospace)
            Text("표준편차\n1.41%", fontFamily = FontFamily.Monospace)
            Text("왜도\n%.2f".format(d.riskMetrics.skewness), fontFamily = FontFamily.Monospace)
            Text("첨도\n%.2f".format(d.riskMetrics.kurtosis), fontFamily = FontFamily.Monospace)
        }
        HistogramChart(Modifier.fillMaxWidth().height(220.dp))
        Text("일간 수익률 (%)                                      점선: 정규분포", color = Q.Tertiary)
    }
    Spacer(Modifier.height(18.dp))
    NoticeCard("첨도 %.1f은 정규분포(3.0)보다 두꺼운 꼬리를 의미합니다.".format(d.riskMetrics.kurtosis), Q.Warning)
}

@Composable
fun ReliabilityTab(wf: WalkForwardDto?, mc: MonteCarloDto?, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Walk-forward", selected == 0) { onSelect(0) }
        Pill("Monte Carlo", selected == 1) { onSelect(1) }
    }
    Spacer(Modifier.height(24.dp))
    if (selected == 0) {
        Text("WALK-FORWARD 분석", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        Text("기간을 5개 윈도우로 나눠 In-sample 학습 → Out-of-sample 검증을 반복합니다.", color = Q.Secondary, fontSize = 17.sp)
        Spacer(Modifier.height(20.dp))
        ChartCard { WalkForwardBars(wf?.windows ?: emptyList(), Modifier.fillMaxWidth().height(250.dp)) }
        Spacer(Modifier.height(16.dp))
        MetricSummary(listOf("평균 IS 수익률" to (wf?.summary?.avgIsReturn ?: 0.0).pct(), "평균 OOS 수익률" to (wf?.summary?.avgOosReturn ?: 0.0).pct(), "OOS / IS" to (wf?.summary?.overfitRatio ?: 0.0).pctNoSign()))
        Spacer(Modifier.height(18.dp))
        NoticeCard("OOS가 IS의 ${(wf?.summary?.overfitRatio ?: 0.0).pctNoSign()} 수준입니다. 일부 오버피팅이 의심됩니다.", Q.Warning)
    } else {
        Text("MONTE CARLO · ${mc?.iterations ?: 0} PATHS", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        Text("과거 일간 수익률을 무작위로 재추출해 미래 경로를 시뮬레이션합니다.", color = Q.Secondary, fontSize = 17.sp)
        Spacer(Modifier.height(20.dp))
        ChartCard { MonteCarloChart(mc, Modifier.fillMaxWidth().height(250.dp)) }
        Spacer(Modifier.height(16.dp))
        MetricSummary(listOf("P5 (최악 5%)" to (mc?.finalReturnDistribution?.p5 ?: 0.0).pct(), "중앙값" to (mc?.finalReturnDistribution?.p50 ?: 0.0).pct(), "P95 (최선 5%)" to (mc?.finalReturnDistribution?.p95 ?: 0.0).pct()))
        Spacer(Modifier.height(18.dp))
        NoticeCard("최악의 5% 시나리오에서도 ${(mc?.finalReturnDistribution?.p5 ?: 0.0).pct()}를 보였습니다.", Q.Info)
    }
}

@Composable
fun TradesTab(trades: TradesPageDto?) {
    Text("거래 내역", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Text("${trades?.total ?: 0} trades", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
    Spacer(Modifier.height(16.dp))
    (trades?.items ?: emptyList()).forEach { trade ->
        Surface(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(trade.side, color = if (trade.side == "BUY") Q.Success else Q.Danger, fontWeight = FontWeight.Bold, modifier = Modifier.width(52.dp))
                Column(Modifier.weight(1f)) {
                    Text(trade.date, fontFamily = FontFamily.Monospace)
                    Text(trade.signal ?: "", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                }
                Text("$${"%.2f".format(trade.price)}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LearningScreen(onHome: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    Scaffold(
        bottomBar = { BottomTabs(selectedIndex = 2, onStrategy = onHome, onHistory = onHistory, onLearn = {}, onSettings = onSettings) },
        containerColor = Q.Background,
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 42.dp, bottom = 24.dp),
        ) {
            item {
                Text("학습", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
                Text("백테스트 결과를 해석하는 기준", color = Q.Tertiary, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(24.dp))
            }
            item {
                LearningCard(
                    title = "수익률보다 먼저 MDD",
                    caption = "최대 낙폭 · drawdown",
                    body = "수익률이 높아도 MDD가 크면 실제 운용 중 버티기 어렵습니다. QuantCheck는 총수익률과 함께 최악의 하락 폭을 먼저 확인하게 구성했습니다.",
                )
                Spacer(Modifier.height(12.dp))
                LearningCard(
                    title = "Sharpe와 Sortino",
                    caption = "위험 대비 성과",
                    body = "Sharpe는 전체 변동성 대비 초과수익을 보고, Sortino는 하방 변동성에 더 집중합니다. 손실 변동이 큰 전략은 Sortino에서 약하게 드러납니다.",
                )
                Spacer(Modifier.height(12.dp))
                LearningCard(
                    title = "Walk-forward",
                    caption = "과최적화 점검",
                    body = "과거 일부 구간에서만 잘 맞는 파라미터인지 확인합니다. OOS 성과가 IS 성과보다 지나치게 낮으면 전략을 단순화하거나 기간을 늘려 다시 검증하세요.",
                )
                Spacer(Modifier.height(12.dp))
                LearningCard(
                    title = "Monte Carlo",
                    caption = "경로 불확실성",
                    body = "같은 평균 수익률도 순서가 달라지면 체감 리스크가 크게 바뀝니다. 최악 5% 경로에서도 감당 가능한 결과인지 확인하는 용도입니다.",
                )
            }
        }
    }
}

@Composable
fun LearningCard(title: String, caption: String, body: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border),
        color = Q.Background,
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(caption, color = Q.Tertiary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Q.Primary)
            Spacer(Modifier.height(8.dp))
            Text(body, color = Q.Secondary, fontSize = 15.sp, lineHeight = 22.sp)
        }
    }
}

@Composable
fun BottomTabs(selectedIndex: Int, onStrategy: () -> Unit, onHistory: () -> Unit, onLearn: () -> Unit, onSettings: () -> Unit) {
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = Q.Primary,
        selectedTextColor = Q.Primary,
        indicatorColor = Q.Surface,
        unselectedIconColor = Q.Secondary,
        unselectedTextColor = Q.Secondary,
    )
    NavigationBar(containerColor = Q.Background) {
        NavigationBarItem(selected = selectedIndex == 0, onClick = onStrategy, icon = { Icon(Icons.Outlined.GridView, null) }, label = { Text("전략") }, colors = itemColors)
        NavigationBarItem(selected = selectedIndex == 1, onClick = onHistory, icon = { Icon(Icons.Outlined.History, null) }, label = { Text("기록") }, colors = itemColors)
        NavigationBarItem(selected = selectedIndex == 2, onClick = onLearn, icon = { Icon(Icons.Outlined.School, null) }, label = { Text("학습") }, colors = itemColors)
        NavigationBarItem(selected = selectedIndex == 3, onClick = onSettings, icon = { Icon(Icons.Outlined.Person, null) }, label = { Text("설정") }, colors = itemColors)
    }
}

@Composable
fun EmptyState(onNewStrategy: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(380.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("아직 저장된 전략이 없습니다.", color = Q.Secondary)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("첫 전략 만들기") { onNewStrategy() }
        }
    }
}

@Composable fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(containerColor = Q.Primary)) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun OutlineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(containerColor = Q.Background, contentColor = Q.Primary), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border)) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun DividerLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Hairline(Modifier.weight(1f))
        Text(text, Modifier.padding(horizontal = 14.dp), color = Q.Tertiary)
        Hairline(Modifier.weight(1f))
    }
}

@Composable fun Hairline(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Q.Border))

@Composable fun ChartCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border), color = Q.Background) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable fun NoticeCard(text: String, color: Color) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border), color = Q.Background) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(54.dp).background(color))
            Spacer(Modifier.width(14.dp))
            Text(text, color = Q.Secondary, fontSize = 16.sp)
        }
    }
}

@Composable fun MetricTile(label: String, value: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Q.Surface).padding(16.dp)) {
        Column {
            Text(label, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            Text(value, color = color, fontSize = 25.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(sub, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable fun MetricCard(label: String, value: String, sub: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier.height(120.dp), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border), color = Q.Background) {
        Column(Modifier.padding(16.dp)) {
            Text(label, color = Q.Tertiary, fontFamily = FontFamily.Monospace)
            Text(value, color = color, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Text(sub, color = Q.Tertiary)
        }
    }
}

@Composable fun MetricSummary(items: List<Pair<String, String>>) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border), color = Q.Background) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, color = Q.Tertiary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(Modifier.clip(CircleShape).clickable(onClick = onClick), color = if (selected) Q.Primary else Q.Background, border = androidx.compose.foundation.BorderStroke(1.dp, Q.Border), shape = CircleShape) {
        Text(text, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), color = if (selected) Q.Background else Q.Secondary, fontFamily = FontFamily.Monospace)
    }
}

@Composable fun LineChart(values: List<Double>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 1.0
        val span = (max - min).takeIf { it != 0.0 } ?: 1.0
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - ((v - min) / span).toFloat() * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(4f, cap = StrokeCap.Round))
    }
}

@Composable fun DualLineChart(primary: List<Double>, secondary: List<Double>, modifier: Modifier) {
    Canvas(modifier) {
        val all = primary + secondary
        if (all.size < 2) return@Canvas
        val min = all.minOrNull() ?: 0.0
        val max = all.maxOrNull() ?: 1.0
        val span = (max - min).takeIf { it != 0.0 } ?: 1.0
        fun draw(values: List<Double>, color: Color, stroke: Float) {
            if (values.size < 2) return
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = size.width * i / (values.size - 1)
                val y = size.height - ((v - min) / span).toFloat() * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        repeat(4) {
            val y = size.height * it / 3
            drawLine(Q.Border, Offset(0f, y), Offset(size.width, y), 1f)
        }
        draw(secondary, Q.Tertiary, 3f)
        draw(primary, Q.Success, 5f)
    }
}

@Composable fun HistogramChart(modifier: Modifier) {
    val bars = listOf(-5, -4, -3, -2, -1, 0, 1, 2, 3, 4, 5).map { it to (6 - abs(it)).coerceAtLeast(1) }
    Canvas(modifier) {
        val w = size.width / bars.size
        bars.forEachIndexed { index, pair ->
            val h = size.height * pair.second / 6f
            drawRect(if (pair.first < 0) Q.Danger.copy(alpha = .75f) else Q.Success.copy(alpha = .8f), topLeft = Offset(index * w + 4, size.height - h), size = androidx.compose.ui.geometry.Size(w - 8, h))
        }
    }
}

@Composable fun WalkForwardBars(windows: List<WalkForwardWindowDto>, modifier: Modifier) {
    Canvas(modifier) {
        val data = if (windows.isEmpty()) listOf(17.0 to 11.0, 21.0 to 12.0, 19.0 to 8.0, 18.0 to 7.0, 15.0 to 8.0) else windows.map { it.isReturn * 100 to it.oosReturn * 100 }
        val max = (data.flatMap { listOf(it.first, it.second) }.maxOrNull() ?: 1.0).toFloat()
        val group = size.width / data.size
        data.forEachIndexed { i, pair ->
            val x = i * group + group * .2f
            val w = group * .24f
            drawRect(Q.Success.copy(alpha = .28f), Offset(x, size.height - size.height * pair.first.toFloat() / max), androidx.compose.ui.geometry.Size(w, size.height * pair.first.toFloat() / max))
            drawRect(Q.Success, Offset(x + w + 8, size.height - size.height * pair.second.toFloat() / max), androidx.compose.ui.geometry.Size(w, size.height * pair.second.toFloat() / max))
        }
    }
}

@Composable fun MonteCarloChart(mc: MonteCarloDto?, modifier: Modifier) {
    val p5 = mc?.quantileCurves?.p5 ?: sampleSmoothLine().map { it * .8 }
    val p50 = mc?.quantileCurves?.p50 ?: sampleSmoothLine()
    val p95 = mc?.quantileCurves?.p95 ?: sampleSmoothLine().map { it * 1.25 }
    DualLineChart(primary = p50, secondary = p95, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun inputColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Q.Primary,
    unfocusedBorderColor = Q.Border,
    focusedLabelColor = Q.Secondary,
    cursorColor = Q.Primary,
)

fun strategyLabel(strategy: StrategyDto): String =
    when (strategy.type) {
        "MA_CROSS" -> "MA ${(strategy.params["short_ma"] ?: 20.0).toInt()}/${(strategy.params["long_ma"] ?: 60.0).toInt()}"
        "MOMENTUM" -> "Momentum"
        else -> "Vol breakout"
    }

fun Double.pct(): String = "%+.1f%%".format(this * 100)
fun Double.pctNoSign(): String = "%.0f%%".format(this * 100)
fun Double.pctPoint(): String = "%+.1f%%p".format(this * 100)

fun money(value: Double): String = NumberFormat.getCurrencyInstance(Locale.US).format(value)
fun sampleUpLine(): List<Double> = listOf(1.0, 1.04, 1.02, 1.09, 1.13, 1.25, 1.21, 1.35, 1.42, 1.36, 1.52, 1.61, 1.74, 1.69, 1.88, 2.02, 1.95, 2.17, 2.29, 2.22, 2.36)
fun sampleSmoothLine(): List<Double> = sampleUpLine().mapIndexed { i, v -> 1.0 + (v - 1.0) * .68 + i * .01 }
fun sampleDrawdown(): List<Double> = listOf(0.0, -0.04, -0.01, -0.09, -0.03, -0.14, -0.05, -0.18, -0.08, -0.02, -0.1, -0.04, -0.16, -0.03, -0.08, -0.12)
