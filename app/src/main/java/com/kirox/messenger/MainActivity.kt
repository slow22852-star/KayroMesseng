package com.kirox.messenger

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.media.MediaPlayer
import java.io.File
import android.net.Uri
import android.os.Build
import android.graphics.ImageDecoder
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.MediaController
import android.os.Bundle
import android.graphics.Color as AndroidColor
import android.widget.ImageView
import android.widget.VideoView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.net.URL
import java.util.Locale

private var darkPalette by mutableStateOf(true)
private val Ink get() = if (darkPalette) Color(0xFFF3F4F8) else Color(0xFF20242C)
private val Muted get() = if (darkPalette) Color(0xFFA3A9B5) else Color(0xFF858B96)
private val Line get() = if (darkPalette) Color(0xFF303744) else Color(0xFFE9EBEF)
private val Accent = Color(0xFF8A7CFF)
private val Page get() = if (darkPalette) Color(0xFF080B12) else Color(0xFFF7F8FA)
private val SurfaceWhite get() = if (darkPalette) Color(0xFF141923) else Color.White
private val PaleAccent get() = if (darkPalette) Color(0xFF27233E) else Color(0xFFEEF0FF)

private val MAIN_TABS = listOf("Чаты", "Звонки", "Профиль")
private var appLanguage by mutableStateOf("ru")

private fun localized(value: String): String {
    val dictionaries = mapOf(
        "en" to mapOf("Чаты" to "Chats", "Контакты" to "Contacts", "Каналы" to "Channels", "Профиль" to "Profile", "Поиск" to "Search", "Сообщение" to "Message", "Начните общение" to "Start a conversation", "В сети" to "Online", "печатает…" to "typing…", "Изменить аватар" to "Change avatar", "Изменить профиль" to "Edit profile", "Безопасность" to "Security", "Уведомления" to "Notifications", "Конфиденциальность" to "Privacy", "Оформление" to "Appearance", "Язык" to "Language", "О приложении" to "About", "Добавить" to "Add", "Создать" to "Create", "Отправить" to "Send", "Ответить" to "Reply", "Удалить" to "Delete", "Подписка активна" to "Subscription active", "Получить номер" to "Get number"),
        "uk" to mapOf("Чаты" to "Чати", "Контакты" to "Контакти", "Каналы" to "Канали", "Профиль" to "Профіль", "Поиск" to "Пошук", "Сообщение" to "Повідомлення", "Начните общение" to "Почніть спілкування", "В сети" to "У мережі", "печатает…" to "друкує…", "Изменить аватар" to "Змінити аватар", "Изменить профиль" to "Редагувати профіль", "Безопасность" to "Безпека", "Уведомления" to "Сповіщення", "Конфиденциальность" to "Конфіденційність", "Оформление" to "Оформлення", "Язык" to "Мова", "О приложении" to "Про застосунок", "Добавить" to "Додати", "Создать" to "Створити", "Отправить" to "Надіслати", "Ответить" to "Відповісти", "Удалить" to "Видалити", "Подписка активна" to "Підписка активна", "Получить номер" to "Отримати номер"),
        "be" to mapOf("Чаты" to "Чаты", "Контакты" to "Кантакты", "Каналы" to "Каналы", "Профиль" to "Профіль", "Поиск" to "Пошук", "Сообщение" to "Паведамленне", "Начните общение" to "Пачніце размову", "В сети" to "У сетцы", "печатает…" to "піша…", "Изменить аватар" to "Змяніць аватар", "Изменить профиль" to "Змяніць профіль", "Безопасность" to "Бяспека", "Уведомления" to "Апавяшчэнні", "Конфиденциальность" to "Прыватнасць", "Оформление" to "Афармленне", "Язык" to "Мова", "О приложении" to "Пра праграму", "Добавить" to "Дадаць", "Создать" to "Стварыць", "Отправить" to "Адправіць", "Ответить" to "Адказаць", "Удалить" to "Выдаліць", "Подписка активна" to "Падпіска актыўная", "Получить номер" to "Атрымаць нумар")
    )
    val extra = mapOf(
        "en" to mapOf("Пока здесь пусто" to "Nothing here yet", "Создай чат, группу или канал" to "Create a chat, group or channel", "Добавить контакт" to "Add contact", "Контактов пока нет" to "No contacts yet", "Вложение" to "Attachment", "Ответ на сообщение" to "Replying to", "Отмена" to "Cancel", "Закрыть" to "Close", "Сохранить" to "Save", "Изменить профиль" to "Edit profile", "Выбери язык интерфейса" to "Choose interface language", "Ваш KayroMess ID" to "Your KayroMess ID", "Внутренний номер KayroMess" to "Internal KayroMess number", "Твой номер KayroMess" to "Your KayroMess number", "Панель администратора" to "Admin panel", "Панель разработчика" to "Developer panel", "Звонок KayroMess — демо" to "KayroMess call — demo", "Голосовой звонок" to "Voice call", "Видеозвонок" to "Video call", "Готово" to "Done"),
        "uk" to mapOf("Пока здесь пусто" to "Тут поки порожньо", "Создай чат, группу или канал" to "Створи чат, групу або канал", "Добавить контакт" to "Додати контакт", "Контактов пока нет" to "Контактів поки немає", "Вложение" to "Вкладення", "Ответ на сообщение" to "Відповідь на повідомлення", "Отмена" to "Скасувати", "Закрыть" to "Закрити", "Сохранить" to "Зберегти", "Изменить профиль" to "Редагувати профіль", "Выбери язык интерфейса" to "Обери мову інтерфейсу", "Ваш KayroMess ID" to "Ваш KayroMess ID", "Внутренний номер KayroMess" to "Внутрішній номер KayroMess", "Твой номер KayroMess" to "Твій номер KayroMess", "Панель администратора" to "Панель адміністратора", "Панель разработчика" to "Панель розробника", "Звонок KayroMess — демо" to "Дзвінок KayroMess — демо", "Голосовой звонок" to "Голосовий дзвінок", "Видеозвонок" to "Відеодзвінок", "Готово" to "Готово"),
        "be" to mapOf("Пока здесь пусто" to "Пакуль тут пуста", "Создай чат, группу или канал" to "Ствары чат, групу або канал", "Добавить контакт" to "Дадаць кантакт", "Контактов пока нет" to "Пакуль няма кантактаў", "Вложение" to "Укладанне", "Ответ на сообщение" to "Адказ на паведамленне", "Отмена" to "Адмена", "Закрыть" to "Закрыць", "Сохранить" to "Захаваць", "Изменить профиль" to "Змяніць профіль", "Выбери язык интерфейса" to "Выберы мову інтэрфейсу", "Ваш KayroMess ID" to "Ваш KayroMess ID", "Внутренний номер KayroMess" to "Унутраны нумар KayroMess", "Твой номер KayroMess" to "Твой нумар KayroMess", "Панель администратора" to "Панэль адміністратара", "Панель разработчика" to "Панэль распрацоўшчыка", "Звонок KayroMess — демо" to "Званок KayroMess — дэма", "Голосовой звонок" to "Галасавы званок", "Видеозвонок" to "Відэазванок", "Готово" to "Гатова")
    )
    return dictionaries[appLanguage]?.get(value) ?: extra[appLanguage]?.get(value) ?: value
}

data class KMMessage(
    val id: Long,
    val text: String,
    val mine: Boolean,
    val time: String,
    val reaction: String = "",
    val reply: String = "",
    val edited: Boolean = false,
    val replyToId: Long? = null,
    val forwardedFrom: String = "",
    val mediaUri: String = "",
    val mediaType: String = "",
    val replyPreview: String = "",
    val read: Boolean = false,
    val caption: String = "",
    val animateText: Boolean = false,
    val giftKey: String = "",
    val giftId: Long = 0L
)

data class KMChat(
    val id: Long,
    val title: String,
    val kind: String,
    val subtitle: String = "",
    val messages: List<KMMessage> = emptyList(),
    val avatar: String = ""
)

class MainActivity : ComponentActivity() {
    private fun saveInviteFromIntent(source: android.content.Intent?) {
        val uri = source?.data ?: return
        val code = uri.lastPathSegment?.takeIf { uri.host == "kayromesseng.freesrv.com" && uri.path?.startsWith("/join/") == true } ?: return
        getSharedPreferences("kayromess_v2", Context.MODE_PRIVATE).edit().putString("pending_group_invite", code).apply()
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        saveInviteFromIntent(intent)
        recreate()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkPalette = true
        val bars = if (darkPalette) AndroidColor.rgb(17, 23, 34) else AndroidColor.rgb(247, 248, 250)
        window.statusBarColor = bars
        window.navigationBarColor = bars
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.decorView.systemUiVisibility = if (darkPalette) 0 else android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { KayroMessRoot() }
    }
}

@Composable
private fun KayroMessRoot() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("kayromess_v2", Context.MODE_PRIVATE) }
    var authToken by remember { mutableStateOf(prefs.getString("auth_token", "") ?: "") }
    LaunchedEffect(Unit) {
        darkPalette = true
        prefs.edit().putBoolean("dark_theme", true).apply()
        appLanguage = prefs.getString("language", "ru") ?: "ru"
    }
    SideEffect {
        val activity = context as? ComponentActivity
        activity?.window?.apply {
            statusBarColor = (if (darkPalette) AndroidColor.rgb(17, 23, 34) else AndroidColor.rgb(247, 248, 250))
            navigationBarColor = (if (darkPalette) AndroidColor.rgb(17, 23, 34) else AndroidColor.rgb(247, 248, 250))
            decorView.systemUiVisibility = if (darkPalette) 0 else android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }
    if (authToken.isBlank()) {
        MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF7888F2), background = Color(0xFF101725), surface = Color(0xFF1A2536))) {
            AuthFlowScreen { token, id, name, username, avatar, isAdmin ->
                prefs.edit().putString("auth_token", token).putString("user_id", id)
                    .putString("name", name).putString("username", username).putString("avatar", avatar).putBoolean("is_admin", isAdmin).apply()
                authToken = token
            }
        }
        return
    }
    var chats by remember {
        val saved = loadChats(prefs)
        val initial = if (!prefs.getBoolean("service_channel_migrated", false)) {
            val preserved = saved.flatMap { it.messages }.distinctBy { it.id }.sortedBy { it.id }
            listOf(KMChat(1, "Служба KayroMess", "Канал", "Официальные новости и помощь", preserved)).also {
                saveChats(prefs, it)
                prefs.edit().putBoolean("service_channel_migrated", true).apply()
            }
        } else saved
        val withFavorites = if (initial.any { it.id == -700L }) initial else initial + KMChat(-700L, "Избранное", "Избранное", "Личные заметки")
        saveChats(prefs, withFavorites)
        mutableStateOf(withFavorites)
    }
    var onlineCount by remember { mutableIntStateOf(0) }
    var serverConnected by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("Чаты") }
    var activeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var createOpen by remember { mutableStateOf(false) }
    var addContactOpen by remember { mutableStateOf(false) }
    var adminNewsOpen by remember { mutableStateOf(false) }
    var adminNewsError by remember { mutableStateOf("") }
    var isAdmin by remember { mutableStateOf(prefs.getBoolean("is_admin", false)) }
    val userId = remember { prefs.getString("user_id", null) ?: ("KM-" + java.util.UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.ROOT)).also { prefs.edit().putString("user_id", it).apply() } }
    var selectedMessage by remember { mutableStateOf<Pair<Long, KMMessage>?>(null) }
    var forwardingMessage by remember { mutableStateOf<Pair<Long, KMMessage>?>(null) }
    var infoMessage by remember { mutableStateOf<KMMessage?>(null) }
    var infoChatId by remember { mutableStateOf<Long?>(null) }
    var messageReaders by remember { mutableStateOf(listOf<JSONObject>()) }
    var editor by remember { mutableStateOf<Pair<Long, KMMessage>?>(null) }
    var profileName by rememberSaveable { mutableStateOf(prefs.getString("name", "Пользователь") ?: "Пользователь") }
    var profileUsername by rememberSaveable { mutableStateOf(prefs.getString("username", "kirox") ?: "kirox") }
    var profileBio by rememberSaveable { mutableStateOf(prefs.getString("bio", "") ?: "") }
    var profileAvatar by rememberSaveable { mutableStateOf(prefs.getString("avatar", "") ?: "") }
    var nicknamePhoto by rememberSaveable { mutableStateOf(prefs.getString("nickname_photo", "") ?: "") }
    var profileBannerUrl by rememberSaveable { mutableStateOf(prefs.getString("profile_banner_url", "") ?: "") }
    var profileBannerType by rememberSaveable { mutableStateOf(prefs.getString("profile_banner_type", "") ?: "") }
    var profileEdit by remember { mutableStateOf(false) }
    var developerBadge by remember { mutableStateOf(false) }
    var partnerBadge by remember { mutableStateOf(false) }
    var badgeManagerOpen by remember { mutableStateOf(false) }
    var badgeTarget by remember { mutableStateOf("") }
    var grimsTargetAmount by rememberSaveable { mutableStateOf("1000") }
    var chatActionTarget by remember { mutableStateOf<KMChat?>(null) }
    var groupInvitePreview by remember { mutableStateOf<JSONObject?>(null) }
    var groupDetails by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(authToken) {
        val pending = prefs.getString("pending_group_invite", "").orEmpty()
        if (authToken.isNotBlank() && pending.isNotBlank()) {
            try {
                val result = KayroApi.previewGroupInvite(authToken, pending)
                groupInvitePreview = (result.optJSONObject("group") ?: JSONObject()).put("invite_code", pending)
                prefs.edit().remove("pending_group_invite").apply()
            } catch (e: Exception) {
                prefs.edit().remove("pending_group_invite").apply()
                Toast.makeText(context, e.message ?: "Приглашение недействительно", Toast.LENGTH_LONG).show()
            }
        }
    }
    var pinnedChatIds by remember { mutableStateOf(prefs.getStringSet("pinned_chat_ids", emptySet())?.toSet() ?: emptySet()) }
    var badgeDeveloper by remember { mutableStateOf(false) }
    var badgePartner by remember { mutableStateOf(false) }
    var deletingMessageId by remember { mutableStateOf<Long?>(null) }
    var peerOnline by remember { mutableStateOf(false) }
    var peerTyping by remember { mutableStateOf(false) }
    var lastTypingSentAt by remember { mutableLongStateOf(0L) }
    var internalNumber by rememberSaveable { mutableStateOf("") }
    var hasSubscription by remember { mutableStateOf(false) }
    var accountBanned by remember { mutableStateOf(false) }
    var accountBanReason by remember { mutableStateOf("") }
    var banDialogOpen by remember { mutableStateOf(false) }
    var banReasonInput by rememberSaveable { mutableStateOf("") }
    var appealDialogOpen by remember { mutableStateOf(false) }
    var appealText by rememberSaveable { mutableStateOf("") }
    var appealInboxOpen by remember { mutableStateOf(false) }
    var appealItems by remember { mutableStateOf<JSONArray?>(null) }
    var badgeInfo by remember { mutableStateOf("") }
    var subscriptionUntil by remember { mutableLongStateOf(0L) }
    var numberDialog by remember { mutableStateOf(false) }
    var callDemoOpen by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var subscriptionDays by rememberSaveable { mutableStateOf("30") }
    var peerLastSeen by remember { mutableLongStateOf(0L) }
    var openedUser by remember { mutableStateOf<JSONObject?>(null) }
    var openedUserOnline by remember { mutableStateOf(false) }
    var openedUserLastSeen by remember { mutableLongStateOf(0L) }
    var showUserProfile by rememberSaveable { mutableStateOf(false) }
    var giftRecipientId by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    var replyToId by rememberSaveable { mutableStateOf<Long?>(null) }
    var settingsPage by rememberSaveable { mutableStateOf("") }
    var securityLock by rememberSaveable { mutableStateOf(prefs.getBoolean("security_lock", false)) }
    var notifications by rememberSaveable { mutableStateOf(prefs.getBoolean("notifications", true)) }
    var hidePhone by rememberSaveable { mutableStateOf(prefs.getBoolean("hide_phone", true)) }
    var hideLastSeen by rememberSaveable { mutableStateOf(prefs.getBoolean("hide_last_seen", false)) }
    var stickerPanel by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val denied = result.filterValues { !it }.keys
        if (denied.isNotEmpty()) Toast.makeText(context, "Некоторые функции будут недоступны без разрешений: " + denied.joinToString(), Toast.LENGTH_LONG).show()
    }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("runtime_permissions_requested", false)) {
            val needed = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) needed += Manifest.permission.POST_NOTIFICATIONS
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) needed += Manifest.permission.RECORD_AUDIO
            if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
            prefs.edit().putBoolean("runtime_permissions_requested", true).apply()
        }
    }
    val active = chats.firstOrNull { it.id == activeId }

    fun persist(updated: List<KMChat>) {
        chats = updated
        saveChats(prefs, updated)
    }
    LaunchedEffect(authToken) {
        try {
            val currentProfile = KayroApi.profileMe(authToken).optJSONObject("user") ?: JSONObject()
            developerBadge = currentProfile.optBoolean("developer_badge")
            partnerBadge = currentProfile.optBoolean("partner_badge")
            isAdmin = currentProfile.optBoolean("is_admin")
            internalNumber = currentProfile.optString("internal_number")
            hasSubscription = currentProfile.optBoolean("has_subscription") || isAdmin
            accountBanned = currentProfile.optBoolean("is_banned")
            accountBanReason = currentProfile.optString("ban_reason")
            subscriptionUntil = currentProfile.optLong("subscription_until")
            appLanguage = prefs.getString("language", "ru") ?: "ru"
            prefs.edit().putBoolean("is_admin", isAdmin).apply()
            prefs.edit().putString("surname", currentProfile.optString("surname")).apply()
            if (currentProfile.optString("avatar").isNotBlank()) profileAvatar = currentProfile.optString("avatar")
            nicknamePhoto = currentProfile.optString("nickname_photo")
            profileBannerUrl = currentProfile.optString("banner_url")
            profileBannerType = currentProfile.optString("banner_type")
            prefs.edit().putString("avatar", profileAvatar).putString("nickname_photo", nicknamePhoto).putString("profile_banner_url", profileBannerUrl).putString("profile_banner_type", profileBannerType).apply()
        } catch (_: Exception) { }
        while (true) {
            try {
                KayroApi.ping(authToken)
                onlineCount = KayroApi.presence(authToken).optInt("online", 0)
                serverConnected = true
                val items = KayroApi.news(authToken).optJSONArray("items")
                if (items != null) {
                    val official = chats.firstOrNull { it.title == "Служба KayroMess" }
                        ?: KMChat(1, "Служба KayroMess", "Канал", "Официальные новости и помощь")
                    val downloaded = (0 until items.length()).map { index ->
                        val item = items.getJSONObject(index)
                        val stamp = item.optLong("created_at") * 1000L
                        KMMessage(
                            id = item.optLong("id"),
                            text = item.optString("title") + "\n\n" + item.optString("body"),
                            mine = false,
                            time = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(stamp)),
                            forwardedFrom = "Официальная служба"
                        )
                    }
                    val downloadedIds = downloaded.map { it.id }.toSet()
                    val merged = (official.messages.filterNot { downloadedIds.contains(it.id) } + downloaded).sortedBy { it.id }
                    if (merged != official.messages || chats.none { it.title == official.title }) {
                        val updated = if (chats.any { it.title == official.title }) chats.map { if (it.title == official.title) it.copy(messages = merged) else it } else listOf(official.copy(messages = merged)) + chats
                        chats = updated
                        saveChats(prefs, updated)
                    }
                }
            } catch (_: Exception) {
                serverConnected = false
            }
            delay(30_000)
        }
    }


    LaunchedEffect(authToken) {
        while (true) {
            try {
                val items = KayroApi.inbox(authToken).optJSONArray("items") ?: JSONArray()
                val groupItems = KayroApi.groups(authToken).optJSONArray("items") ?: JSONArray()
                for (g in 0 until groupItems.length()) {
                    val group = groupItems.getJSONObject(g)
                    val gid = group.optString("id")
                    if (gid.isNotBlank() && chats.none { it.subtitle.contains(gid) }) {
                        val item = KMChat(System.currentTimeMillis() + g, group.optString("title"), "Группа", "GROUP: " + gid)
                        persist(listOf(item) + chats)
                    }
                }
                for (i in 0 until items.length()) {
                    val entry = items.getJSONObject(i)
                    val user = entry.optJSONObject("user") ?: continue
                    val peerId = user.optString("id")
                    val existing = chats.firstOrNull { it.subtitle.contains(peerId) }
                    if (existing == null && peerId.isNotBlank()) {
                        val title = listOf(user.optString("name"), user.optString("surname")).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }
                        val created = KMChat(System.currentTimeMillis() + i, title, "Личный чат", "ID: " + peerId + " · @" + user.optString("username"), avatar = user.optString("avatar"))
                        persist(listOf(created) + chats)
                    } else if (existing != null && (existing.avatar != user.optString("avatar") || existing.title != listOf(user.optString("name"), user.optString("surname")).filter { it.isNotBlank() }.joinToString(" "))) {
                        val title = listOf(user.optString("name"), user.optString("surname")).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }
                        persist(chats.map { if (it.id == existing.id) it.copy(title = title, subtitle = "ID: " + peerId + " · @" + user.optString("username"), avatar = user.optString("avatar")) else it })
                    }
                }
            } catch (_: Exception) { }
            delay(1800)
        }
    }

    LaunchedEffect(authToken, activeId) {
        val selected = chats.firstOrNull { it.id == activeId }
        val peerId = selected?.let {
            when {
                it.kind == "Избранное" -> userId
                it.subtitle.contains("GROUP:") -> it.subtitle.substringAfter("GROUP:").trim()
                else -> Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(it.subtitle)?.groupValues?.get(1)
            }
        }
        if ((selected?.kind == "Личный чат" || selected?.kind == "Группа" || selected?.kind == "Избранное") && peerId != null) {
            var presenceCounter = 0
            while (true) {
                try {
                    val response = KayroApi.messages(authToken, peerId)
                    val items = response.optJSONArray("items") ?: JSONArray()
                    val incoming = (0 until items.length()).map { index ->
                        val item = items.getJSONObject(index)
                        KMMessage(item.optLong("id"), if (selected.kind == "Группа" && item.optString("media_type") != "system" && item.optString("sender_id") != userId) item.optString("sender_name", "Участник") + ": " + item.optString("text") else item.optString("text"), item.optString("sender_id") == userId,
                            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.optLong("created_at") * 1000L)),
                            reaction = item.optString("reaction"),
                            replyToId = item.optLong("reply_to_id").takeIf { it > 0 },
                            replyPreview = item.optString("reply_preview"),
                            read = item.optLong("read_at") > 0,
                            mediaUri = if (item.optString("media_url").isNotBlank()) KayroApi.absoluteMediaUrl(item.optString("media_url")) else "",
                            mediaType = item.optString("media_type"),
                            caption = item.optString("caption"),
                            giftKey = item.optString("gift_key"),
                            giftId = item.optLong("gift_id"))
                    }
                    val current = chats.firstOrNull { it.id == selected.id }
                    if (current != null) {
                        val serverIds = incoming.map { it.id }.toSet()
                        val localAttachments = current.messages.filter { it.mediaType.isNotBlank() && it.id !in serverIds }
                        val merged = (localAttachments + incoming).sortedBy { it.id }
                        if (merged != current.messages) persist(chats.map { if (it.id == selected.id) it.copy(messages = merged) else it })
                        KayroApi.markRead(authToken, peerId)
                    }
                    if (presenceCounter++ % 10 == 0) {
                        val presence = KayroApi.userPresence(authToken, peerId)
                        peerOnline = presence.optBoolean("online")
                        peerLastSeen = presence.optLong("last_seen")
                    }
                    peerTyping = KayroApi.isPeerTyping(authToken, peerId)
                } catch (_: Exception) { }
                delay(1000)
            }
        }
    }

    fun updateMessage(chatId: Long, message: KMMessage) {
        persist(chats.map { c -> if (c.id == chatId) c.copy(messages = c.messages.map { if (it.id == message.id) message else it }) else c })
    }
    fun sendMessage(text: String) {
        val target = chats.firstOrNull { it.id == activeId } ?: return
        if (text.isBlank()) return
        val recipientId = when {
            target.kind == "Избранное" -> userId
            target.subtitle.contains("GROUP:") -> target.subtitle.substringAfter("GROUP:").trim()
            else -> Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(target.subtitle)?.groupValues?.get(1)
        }
        if ((target.kind == "Личный чат" || target.kind == "Группа" || target.kind == "Избранное") && recipientId != null) {
            scope.launch {
                try {
                    val response = KayroApi.sendMessage(authToken, recipientId, text.trim(), replyToId)
                    val item = response.optJSONObject("message") ?: JSONObject()
                    val stamp = item.optLong("created_at") * 1000L
                    val message = KMMessage(
                        id = item.optLong("id"), text = item.optString("text"), mine = true,
                        time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(stamp)),
                        replyToId = replyToId,
                        replyPreview = target.messages.firstOrNull { it.id == replyToId }?.text?.take(90) ?: "",
                        animateText = true
                    )
                    persist(chats.map { if (it.id == target.id) it.copy(messages = (it.messages.filterNot { m -> m.id == message.id } + message).sortedBy { m -> m.id }) else it })
                    draft = ""; replyToId = null
                } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось отправить сообщение", Toast.LENGTH_LONG).show() }
            }
        } else {
            val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val message = KMMessage(System.currentTimeMillis(), text.trim(), true, now, replyToId = replyToId, replyPreview = target.messages.firstOrNull { it.id == replyToId }?.text?.take(90) ?: "", animateText = true)
            persist(chats.map { if (it.id == target.id) it.copy(messages = it.messages + message) else it })
            draft = ""; replyToId = null
        }
    }
    fun sendMedia(uri: Uri, type: String) {
        val target = chats.firstOrNull { it.id == activeId } ?: return
        scope.launch {
            try {
                val mime = context.contentResolver.getType(uri) ?: when (type) { "video" -> "video/mp4"; "audio" -> "audio/mp4"; else -> "image/jpeg" }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Не удалось прочитать файл")
                if (bytes.size > 12 * 1024 * 1024) throw IllegalStateException("Максимальный размер файла — 12 МБ")
                val peerId = when {
                    target.kind == "Избранное" -> userId
                    target.subtitle.contains("GROUP:") -> target.subtitle.substringAfter("GROUP:").trim()
                    else -> Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(target.subtitle)?.groupValues?.get(1)
                }
                if ((target.kind == "Личный чат" || target.kind == "Группа" || target.kind == "Избранное") && peerId != null) {
                    val uploaded = KayroApi.uploadMedia(authToken, "upload", mime, bytes)
                    val mediaPath = uploaded.optString("media_url")
                    val mediaType = uploaded.optString("media_type", type)
                    val response = KayroApi.sendMediaMessage(authToken, peerId, mediaPath, mediaType, replyToId)
                    val item = response.optJSONObject("message") ?: JSONObject()
                    val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.optLong("created_at") * 1000L))
                    val message = KMMessage(
                        id = item.optLong("id"), text = "", mine = true, time = now,
                        replyToId = replyToId, mediaUri = KayroApi.absoluteMediaUrl(mediaPath),
                        mediaType = mediaType, replyPreview = "Вложение"
                    )
                    persist(chats.map { if (it.id == target.id) it.copy(messages = it.messages + message) else it })
                } else {
                    val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val local = KMMessage(System.currentTimeMillis(), "", true, now, replyToId = replyToId, mediaUri = uri.toString(), mediaType = type)
                    persist(chats.map { if (it.id == target.id) it.copy(messages = it.messages + local) else it })
                }
                replyToId = null
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Не удалось отправить файл", Toast.LENGTH_LONG).show()
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { sendMedia(it, "image") } }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { sendMedia(it, "video") } }
    val gifPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { sendMedia(it, "gif") } }
    val nicknamePhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: throw IllegalStateException("Не удалось открыть изображение")
                val scale = minOf(1f, 256f / maxOf(source.width, source.height))
                val resized = if (scale < 1f) Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true) else source
                val output = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 72, output)
                val encoded = "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (encoded.length > 180000) throw IllegalStateException("Выбери изображение меньшего размера")
                KayroApi.updateProfile(authToken, profileName, prefs.getString("surname", "") ?: "", profileUsername, profileAvatar, encoded, profileBannerUrl, profileBannerType)
                nicknamePhoto = encoded
                prefs.edit().putString("nickname_photo", encoded).apply()
                Toast.makeText(context, "Фото возле ника сохранено для профиля", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось сохранить фото", Toast.LENGTH_LONG).show() }
        }
    }

    val profileBannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) throw IllegalStateException("Выбери изображение или видео")
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Не удалось открыть файл")
                if (bytes.size > 12 * 1024 * 1024) throw IllegalStateException("Баннер должен быть не больше 12 МБ")
                val extension = when (mime.lowercase(Locale.ROOT)) { "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; "video/mp4" -> "mp4"; "video/webm" -> "webm"; "video/quicktime" -> "mov"; else -> "jpg" }
                val uploaded = KayroApi.uploadMedia(authToken, "profile_banner.$extension", mime, bytes)
                val path = uploaded.optString("media_url").takeIf { it.isNotBlank() } ?: throw IllegalStateException("Сервер не вернул адрес загруженного баннера")
                val type = uploaded.optString("media_type").ifBlank { if (mime.startsWith("video/")) "video" else "image" }
                val absolutePath = KayroApi.absoluteMediaUrl(path)
                KayroApi.updateProfile(authToken, profileName, prefs.getString("surname", "") ?: "", profileUsername, profileAvatar, nicknamePhoto, absolutePath, type)
                profileBannerUrl = absolutePath
                profileBannerType = type
                prefs.edit().putString("profile_banner_url", profileBannerUrl).putString("profile_banner_type", type).apply()
                Toast.makeText(context, "Баннер Plus обновлён", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Не удалось сохранить баннер", Toast.LENGTH_LONG).show()
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: throw IllegalStateException("Не удалось открыть изображение")
                val scale = minOf(1f, 480f / maxOf(source.width, source.height))
                val resized = if (scale < 1f) Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true) else source
                val output = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 68, output)
                val encoded = "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (encoded.length > 340000) throw IllegalStateException("Выбери изображение меньшего размера")
                KayroApi.updateProfile(authToken, profileName, prefs.getString("surname", "") ?: "", profileUsername, encoded, nicknamePhoto, profileBannerUrl, profileBannerType)
                profileAvatar = encoded
                prefs.edit().putString("avatar", encoded).apply()
                Toast.makeText(context, "Аватар сохранён", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось сохранить аватар", Toast.LENGTH_LONG).show() }
        }
    }

    MaterialTheme(colorScheme = if (darkPalette) darkColorScheme(primary = Accent, background = Page, surface = SurfaceWhite, onSurface = Ink, onBackground = Ink) else lightColorScheme(primary = Accent, onPrimary = Color.White, background = Page, surface = SurfaceWhite, onSurface = Ink, onBackground = Ink, outline = Line, secondary = Muted)) {
        Surface(Modifier.fillMaxSize(), color = Page) {
            if (accountBanned) {
                BlockedAccountPage(accountBanReason, onAppeal = { appealDialogOpen = true })
            } else if (active != null) {
                if (showUserProfile && openedUser != null) {
                    UserProfilePage(authToken, openedUser!!, openedUserOnline, openedUserLastSeen, isAdmin, onModerate = { banDialogOpen = true }, onGift = { giftRecipientId = openedUser!!.optString("id"); activeId = null; settingsPage = "Kayro Coins" }) { showUserProfile = false }
                } else ChatPage(
                    chat = active, draft = draft, replyToId = replyToId, deletingMessageId = deletingMessageId, peerOnline = peerOnline, peerTyping = peerTyping,
                    onDraft = {
                        draft = it
                        val peerId = Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(active.subtitle)?.groupValues?.get(1)
                        if (peerId != null && it.isNotBlank() && System.currentTimeMillis() - lastTypingSentAt > 1800) {
                            lastTypingSentAt = System.currentTimeMillis()
                            scope.launch { try { KayroApi.typing(authToken, peerId) } catch (_: Exception) { } }
                        }
                    }, onBack = { activeId = null; replyToId = null },
                    onSend = { sendMessage(draft) }, onMessageTap = { selectedMessage = active.id to it },
                    onQuickReact = { message ->
                        updateMessage(active.id, message.copy(reaction = if (message.reaction == "❤️") "" else "❤️"))
                        val peerId = Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(active.subtitle)?.groupValues?.get(1)
                        if (peerId != null) scope.launch { try { KayroApi.setReaction(authToken, message.id, if (message.reaction == "❤️") "" else "❤️") } catch (_: Exception) { } }
                    },
                    onSwipeReply = { message -> replyToId = message.id },
                    onCancelReply = { replyToId = null },
                    onReplyJump = { /* ChatPage handles scrolling internally */ },
                    onPickImage = { imagePicker.launch(arrayOf("image/*")) },
                    onPickVideo = { videoPicker.launch(arrayOf("video/*")) },
                    onPickGif = { gifPicker.launch(arrayOf("image/gif")) },
                    onSendVoice = { uri -> sendMedia(uri, "audio") },
                    onOpenStickers = { stickerPanel = true },
                    onSendSticker = { sticker ->
                        val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                        persist(chats.map { c -> if (c.id == active.id) c.copy(messages = c.messages + KMMessage(System.currentTimeMillis(), sticker, true, now, replyToId = replyToId, mediaType = "sticker", replyPreview = c.messages.firstOrNull { it.id == replyToId }?.text?.take(90) ?: "")) else c })
                        replyToId = null
                        stickerPanel = false
                    },
                    onCallTap = { callDemoOpen = true },
                    onTitleTap = {
                        val peerId = Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(active.subtitle)?.groupValues?.get(1)
                        val groupId = if (active.subtitle.contains("GROUP:")) active.subtitle.substringAfter("GROUP:").trim() else null
                        if (peerId != null) scope.launch {
                            try {
                                val user = KayroApi.lookupUser(authToken, peerId).optJSONObject("user") ?: JSONObject()
                                val presence = KayroApi.userPresence(authToken, peerId)
                                openedUser = user
                                openedUserOnline = presence.optBoolean("online")
                                openedUserLastSeen = presence.optLong("last_seen")
                                showUserProfile = true
                            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось открыть профиль", Toast.LENGTH_SHORT).show() }
                        } else if (groupId != null) scope.launch {
                            try {
                                val rows = KayroApi.groups(authToken).optJSONArray("items") ?: JSONArray()
                                groupDetails = (0 until rows.length()).map { rows.getJSONObject(it) }.firstOrNull { it.optString("id") == groupId }
                                    ?: throw IllegalStateException("Не удалось загрузить информацию о группе")
                            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось открыть группу", Toast.LENGTH_LONG).show() }
                        }
                    },
                    onGroupInviteClick = { code ->
                        scope.launch {
                            try {
                                val result = KayroApi.previewGroupInvite(authToken, code)
                                groupInvitePreview = (result.optJSONObject("group") ?: JSONObject()).put("invite_code", code)
                            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Ссылка группы недействительна", Toast.LENGTH_LONG).show() }
                        }
                    },
                    onUsernameClick = { username ->
                        scope.launch {
                            try {
                                val items = KayroApi.searchUsers(authToken, username).optJSONArray("items") ?: JSONArray()
                                val user = (0 until items.length()).map { items.getJSONObject(it) }.firstOrNull { it.optString("username").equals(username, true) }
                                    ?: throw IllegalStateException("Пользователь @$username не найден")
                                val presence = KayroApi.userPresence(authToken, user.optString("id"))
                                openedUser = user
                                openedUserOnline = presence.optBoolean("online")
                                openedUserLastSeen = presence.optLong("last_seen")
                                showUserProfile = true
                            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось открыть профиль", Toast.LENGTH_SHORT).show() }
                        }
                    }
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.weight(1f).fillMaxWidth().pointerInput(tab) {
                            var drag = 0f
                            detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> drag += amount }, onDragEnd = {
                                val index = MAIN_TABS.indexOf(tab).coerceAtLeast(0)
                                if (drag < -70f) tab = MAIN_TABS[(index + 1).coerceAtMost(MAIN_TABS.lastIndex)]
                                if (drag > 70f) tab = MAIN_TABS[(index - 1).coerceAtLeast(0)]
                                drag = 0f
                            }, onDragCancel = { drag = 0f })
                        }
                    ) {
                        AnimatedContent(targetState = if (settingsPage.isNotBlank()) "settings:$settingsPage" else tab, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "main-pages") { page ->
                            if (page == "settings:Kayro Coins") {
                                EconomyPage(
                                    authToken = authToken,
                                    recipientId = giftRecipientId,
                                    onBack = { settingsPage = ""; giftRecipientId = "" }
                                )
                            } else if (page.startsWith("settings:")) {
                                SettingsPage(
                                    title = page.removePrefix("settings:"),
                                    dark = darkPalette, securityLock = securityLock, notifications = notifications,
                                    hidePhone = hidePhone, hideLastSeen = hideLastSeen, language = appLanguage,
                                    onBack = { settingsPage = "" },
                                    onDark = { darkPalette = it; prefs.edit().putBoolean("dark_theme", it).apply() },
                                    onSecurity = { securityLock = it; prefs.edit().putBoolean("security_lock", it).apply() },
                                    onNotifications = { notifications = it; prefs.edit().putBoolean("notifications", it).apply() },
                                    onHidePhone = { hidePhone = it; prefs.edit().putBoolean("hide_phone", it).apply() },
                                    onHideLastSeen = { hideLastSeen = it; prefs.edit().putBoolean("hide_last_seen", it).apply() },
                                    onLanguage = { appLanguage = it; prefs.edit().putString("language", it).apply() }
                                )
                            } else when (page) {
                                "Профиль" -> ProfilePage(
                                    profileName, profileUsername, profileBio, profileAvatar, nicknamePhoto, profileBannerUrl, profileBannerType, userId, isAdmin, serverConnected,
                                    developerBadge, partnerBadge, internalNumber, hasSubscription, appLanguage,
                    onAppeals = { scope.launch { try { appealItems = KayroApi.adminAppeals(authToken).optJSONArray("items") ?: JSONArray(); appealInboxOpen = true } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось загрузить апелляции", Toast.LENGTH_LONG).show() } } },
                                    onBadgeInfo = { badgeInfo = it },
                                    onCopyId = { clipboard.setText(AnnotatedString(userId)) },
                                    onEdit = { profileEdit = true },
                                    onAvatarClick = { avatarPicker.launch("image/*") },
                                    onNicknamePhotoClick = { nicknamePhotoPicker.launch("image/*") },
                                    onBannerClick = { if (hasSubscription) profileBannerPicker.launch(arrayOf("image/*", "video/*")) else settingsPage = "KayroMess Plus" },
                                    onShowNumber = { numberDialog = true },
                                    onPublishNews = { adminNewsOpen = true },
                                    onManageBadges = {
                                        if (isAdmin) badgeManagerOpen = true
                                        else Toast.makeText(context, "Сервер пока не распознал этот аккаунт как владельца. Проверь ADMIN_EMAIL в Wispbyte.", Toast.LENGTH_LONG).show()
                                    },
                                    onOptionClick = { settingsPage = it }
                                )
                                "Kayro Coins" -> EconomyPage(authToken = authToken, recipientId = giftRecipientId, onBack = { settingsPage = ""; giftRecipientId = "" })
                                "Уведомления" -> NotificationCenterPage(authToken = authToken, onBack = { settingsPage = "" })
                                "Звонки" -> CallsPage(onOpenChat = { chat -> activeId = chat.id }, onCall = { callDemoOpen = true })
                                "Контакты" -> ContactsPage(chats.filter { it.kind == "Личный чат" }, onOpen = { activeId = it.id }, onAdd = { addContactOpen = true })
                                "Каналы" -> MainListPage("Каналы", chats.filter { it.kind == "Канал" || it.kind == "Группа" }, { activeId = it.id }, { createOpen = true }, showSearch = false, onLongPress = { chatActionTarget = it })
                                else -> MainListPage("KayroMess", chats.filter { it.title.contains(search, true) || it.subtitle.contains(search, true) }.sortedByDescending { pinnedChatIds.contains(it.id.toString()) }, { activeId = it.id }, { createOpen = true }, search, { search = it }, showSearch = true, statusLine = if (serverConnected) "Сейчас онлайн: $onlineCount" else "Подключаемся к серверу…", onContacts = { tab = "Контакты" }, onChannels = { tab = "Каналы" }, onLongPress = { chatActionTarget = it })
                            }
                        }
                    }
                    BottomNavBar(tab, { tab = it; settingsPage = "" })
                }
            }
        }
    }

    if (addContactOpen) AddContactDialog(userId = userId, onDismiss = { addContactOpen = false }) { contactId, complete ->
        val normalized = contactId.trim().uppercase(Locale.ROOT)
        scope.launch {
            try {
                if (normalized.uppercase(Locale.ROOT) == userId) throw IllegalStateException("Это твой собственный ID")
                val user = when {
                    (normalized.matches(Regex("\\d{9}")) || normalized.matches(Regex("\\+\\d{10,12}"))) -> KayroApi.lookupUserByNumber(authToken, normalized).optJSONObject("user") ?: JSONObject()
                    normalized.startsWith("@") || normalized.matches(Regex("[A-Za-z0-9_]{4,20}")) -> {
                        val query = normalized.removePrefix("@")
                        val results = KayroApi.searchUsers(authToken, query).optJSONArray("items") ?: JSONArray()
                        (0 until results.length()).map { results.getJSONObject(it) }.firstOrNull { it.optString("username").equals(query, true) }
                            ?: throw IllegalStateException("Пользователь с таким @username не найден")
                    }
                    else -> KayroApi.lookupUser(authToken, normalized.uppercase(Locale.ROOT)).optJSONObject("user") ?: JSONObject()
                }
                val foundId = user.optString("id")
                val existing = chats.firstOrNull { it.subtitle.contains(foundId) }
                if (existing != null) {
                    activeId = existing.id
                } else {
                    val displayName = listOf(user.optString("name"), user.optString("surname")).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }
                    val contact = KMChat(System.currentTimeMillis(), displayName, "Личный чат", "ID: " + foundId + " · @" + user.optString("username"), avatar = user.optString("avatar"))
                    persist(listOf(contact) + chats)
                    activeId = contact.id
                }
                complete(true, "")
            } catch (e: Exception) {
                complete(false, e.message ?: "Не удалось найти пользователя")
            }
        }
    }

    if (createOpen) CreateChatSheet(onDismiss = { createOpen = false }, onJoin = { code ->
        scope.launch {
            try {
                val result = KayroApi.previewGroupInvite(authToken, code)
                groupInvitePreview = (result.optJSONObject("group") ?: JSONObject()).put("invite_code", code)
                createOpen = false
            } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось вступить", Toast.LENGTH_LONG).show() }
        }
    }) { title, kind ->
        if (kind == "Группа") {
            scope.launch {
                try {
                    val result = KayroApi.createGroup(authToken, title)
                    val group = result.optJSONObject("group") ?: JSONObject()
                    val gid = group.optString("id")
                    val item = KMChat(System.currentTimeMillis(), title, "Группа", "GROUP: " + gid)
                    persist(listOf(item) + chats)
                    clipboard.setText(AnnotatedString(group.optString("invite_url")))
                    Toast.makeText(context, "Группа создана. Ссылка-приглашение скопирована.", Toast.LENGTH_LONG).show()
                    createOpen = false
                    activeId = item.id
                } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось создать группу", Toast.LENGTH_LONG).show() }
            }
        } else {
            val item = KMChat(System.currentTimeMillis(), title, kind, if (kind == "Канал") "Новый канал" else "Недавно создано")
            persist(listOf(item) + chats)
            createOpen = false
            activeId = item.id
        }
    }

    selectedMessage?.let { (chatId, message) ->
        MessageActionsSheet(message, onDismiss = { selectedMessage = null },
            onGiftSell = {
                selectedMessage = null
                if (!message.mine && message.giftId > 0L) scope.launch {
                    try {
                        val result = KayroApi.sellGift(authToken, message.giftId)
                        updateMessage(chatId, message.copy(giftKey = "", text = "Подарок продан"))
                        Toast.makeText(context, "Подарок продан: +${result.optInt("payout")} Grims", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Не удалось продать подарок", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onReact = { reaction ->
                val next = if (message.reaction == reaction) "" else reaction
                updateMessage(chatId, message.copy(reaction = next))
                val peerId = chats.firstOrNull { it.id == chatId }?.let { Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(it.subtitle)?.groupValues?.get(1) }
                if (peerId != null) scope.launch { try { KayroApi.setReaction(authToken, message.id, next) } catch (e: Exception) { Toast.makeText(context, e.message ?: "Реакция не синхронизирована", Toast.LENGTH_SHORT).show() } }
                selectedMessage = null
            },
            onReply = { replyToId = message.id; activeId = chatId; selectedMessage = null },
            onEdit = { if (message.mine) editor = chatId to message; selectedMessage = null },
            onDelete = {
                selectedMessage = null
                deletingMessageId = message.id
                scope.launch {
                    delay(190)
                    try {
                        val targetChat = chats.firstOrNull { it.id == chatId }
                        val peerId = targetChat?.let { Regex("ID:\\s*(KM-[A-Z0-9]{8})").find(it.subtitle)?.groupValues?.get(1) }
                        if (peerId != null && message.mine) KayroApi.deleteMessage(authToken, message.id)
                        persist(chats.map { item -> if (item.id == chatId) item.copy(messages = item.messages.filterNot { it.id == message.id }) else item })
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Не удалось удалить сообщение", Toast.LENGTH_SHORT).show()
                    } finally { deletingMessageId = null }
                }
            },
            onCopy = { clipboard.setText(AnnotatedString(message.text)); selectedMessage = null },
            onForward = { forwardingMessage = chatId to message; selectedMessage = null },
            onInfo = {
                infoMessage = message
                infoChatId = chatId
                messageReaders = emptyList()
                selectedMessage = null
                val targetChat = chats.firstOrNull { it.id == chatId }
                val groupId = targetChat?.subtitle?.substringAfter("GROUP:", "")?.trim().orEmpty()
                if (groupId.startsWith("GR-")) scope.launch {
                    try {
                        val response = KayroApi.messageReaders(authToken, message.id).optJSONArray("items") ?: JSONArray()
                        messageReaders = (0 until response.length()).map { response.getJSONObject(it) }
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Не удалось загрузить прочтения", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    forwardingMessage?.let { (sourceChatId, message) ->
        ForwardPickerSheet(chats.filter { it.id != sourceChatId && it.kind != "Канал" }, onDismiss = { forwardingMessage = null }) { target ->
            val source = chats.firstOrNull { it.id == sourceChatId }?.title ?: "Неизвестный чат"
            val forwarded = message.copy(id = System.currentTimeMillis(), mine = true, time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), reply = "", replyToId = null, forwardedFrom = source)
            persist(chats.map { if (it.id == target.id) it.copy(messages = it.messages + forwarded) else it })
            forwardingMessage = null
        }
    }

    infoMessage?.let { message ->
        AlertDialog(onDismissRequest = { infoMessage = null }, title = { Text("Информация о сообщении") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Отправлено: ${SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault()).format(Date(message.id))}")
                Text(if (message.edited) "Сообщение изменено" else "Сообщение не изменялось")
                Text(if (message.mine) "Отправитель: вы" else "Отправитель: собеседник")
                Text(if (message.mine) { if (message.read) "Прочитано собеседником" else "Отправлено, ожидает прочтения" } else "Получено от собеседника", fontSize = 12.sp, color = Muted)
                val isGroupInfo = chats.firstOrNull { it.id == infoChatId }?.subtitle?.contains("GROUP:") == true
                if (isGroupInfo && message.mine) {
                    HorizontalDivider(color = Line)
                    AnimatedContent(targetState = messageReaders.size, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "group-read-count") { count ->
                        Text("Прочитали · $count", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    AnimatedVisibility(visible = messageReaders.isEmpty(), enter = fadeIn(tween(180)), exit = fadeOut(tween(120))) {
                        Text("Пока никто не прочитал", color = Muted, fontSize = 12.sp)
                    }
                    messageReaders.forEach { reader ->
                        val readerName = listOf(reader.optString("name"), reader.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ").ifBlank { reader.optString("user_id") }
                        val readTime = SimpleDateFormat("dd.MM в HH:mm", Locale.getDefault()).format(Date(reader.optLong("read_at") * 1000L))
                        Text("$readerName · $readTime", color = Muted, fontSize = 12.sp)
                    }
                }
            } }, confirmButton = { TextButton(onClick = { infoMessage = null; infoChatId = null; messageReaders = emptyList() }) { Text(localized("Закрыть")) } })
    }

    editor?.let { (chatId, old) -> EditMessageDialog(old.text, onDismiss = { editor = null }) { newText -> updateMessage(chatId, old.copy(text = newText, edited = true)); editor = null } }

    groupDetails?.let { group ->
        val inviteUrl = "https://kayromesseng.freesrv.com/join/" + group.optString("invite_code")
        AlertDialog(
            onDismissRequest = { groupDetails = null },
            title = { Text(group.optString("title"), color = Ink) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Группа KayroMess · " + group.optInt("members") + " участников", color = Muted)
                Text(inviteUrl, color = Accent, fontSize = 12.sp)
                Text("Отправь эту ссылку, чтобы пригласить участников.", color = Muted, fontSize = 12.sp)
            } },
            confirmButton = { TextButton(onClick = {
                clipboard.setText(AnnotatedString(inviteUrl))
                Toast.makeText(context, "Ссылка группы скопирована", Toast.LENGTH_SHORT).show()
            }) { Text("Копировать ссылку") } },
            dismissButton = { TextButton(onClick = { groupDetails = null }) { Text("Закрыть") } }
        )
    }

    groupInvitePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { groupInvitePreview = null },
            title = { Text(preview.optString("title"), color = Ink) },
            text = { Column {
                Text("Группа KayroMess", color = Accent, fontWeight = FontWeight.SemiBold)
                Text("Участников: " + preview.optInt("members"), color = Muted, modifier = Modifier.padding(top = 5.dp))
                Text("После вступления группа появится в списке чатов.", color = Muted, modifier = Modifier.padding(top = 8.dp))
            } },
            confirmButton = { Button(onClick = {
                val code = preview.optString("invite_code")
                scope.launch {
                    try {
                        val result = KayroApi.joinGroup(authToken, code)
                        val group = result.optJSONObject("group") ?: JSONObject()
                        val gid = group.optString("id")
                        val item = KMChat(System.currentTimeMillis(), group.optString("title"), "Группа", "GROUP: " + gid)
                        persist(listOf(item) + chats.filterNot { it.subtitle.contains(gid) })
                        activeId = item.id
                        groupInvitePreview = null
                        Toast.makeText(context, "Ты вступил в группу", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось вступить", Toast.LENGTH_LONG).show() }
                }
            }) { Text("Вступить") } },
            dismissButton = { TextButton(onClick = { groupInvitePreview = null }) { Text("Отмена") } }
        )
    }

    chatActionTarget?.let { target ->
        AlertDialog(onDismissRequest = { chatActionTarget = null }, title = { Text(target.title, color = Ink) }, text = { Text("Действия с чатом или группой", color = Muted) }, confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { val key = target.id.toString(); pinnedChatIds = if (pinnedChatIds.contains(key)) pinnedChatIds - key else pinnedChatIds + key; prefs.edit().putStringSet("pinned_chat_ids", pinnedChatIds).apply(); chatActionTarget = null }) { Text(if (pinnedChatIds.contains(target.id.toString())) "Открепить" else "Закрепить") }
                TextButton(onClick = { persist(chats.filterNot { it.id == target.id }); if (activeId == target.id) activeId = null; pinnedChatIds = pinnedChatIds - target.id.toString(); prefs.edit().putStringSet("pinned_chat_ids", pinnedChatIds).apply(); chatActionTarget = null }) { Text("Удалить", color = Color(0xFFE36B78)) }
            }
        }, dismissButton = { TextButton(onClick = { chatActionTarget = null }) { Text("Отмена") } })
    }

    if (badgeManagerOpen && isAdmin) AlertDialog(
        onDismissRequest = { badgeManagerOpen = false },
        title = { Text("Панель разработчика") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Выдача значков и KayroMess Plus пользователям.", color = Muted, fontSize = 12.sp)
            OutlinedTextField(value = badgeTarget, onValueChange = { badgeTarget = it.uppercase(Locale.ROOT).take(11) }, label = { Text("ID пользователя KM-XXXXXXXX") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(badgeDeveloper, { badgeDeveloper = it }); Text("Галочка разработчика") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(badgePartner, { badgePartner = it }); Text("Значок партнёра") }
            OutlinedTextField(value = subscriptionDays, onValueChange = { subscriptionDays = it.filter(Char::isDigit).take(4) }, label = { Text("Дней подписки Plus (0 — снять)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            Divider()
            Text("Начисление Grims", color = Ink, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = grimsTargetAmount, onValueChange = { grimsTargetAmount = it.filter(Char::isDigit).take(9) }, label = { Text("Количество Grims") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        } },
        confirmButton = { Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = {
                scope.launch { try { KayroApi.setBadges(authToken, badgeTarget.trim(), badgeDeveloper, badgePartner); Toast.makeText(context, "Значки обновлены", Toast.LENGTH_SHORT).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось обновить значки", Toast.LENGTH_LONG).show() } }
            }, enabled = badgeTarget.matches(Regex("KM-[A-Z0-9]{8}"))) { Text("Значки") }
            Button(onClick = {
                scope.launch { try { KayroApi.grantSubscription(authToken, badgeTarget.trim(), subscriptionDays.toIntOrNull() ?: 30); Toast.makeText(context, "Подписка обновлена", Toast.LENGTH_SHORT).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось выдать подписку", Toast.LENGTH_LONG).show() } }
            }, enabled = badgeTarget.matches(Regex("KM-[A-Z0-9]{8}"))) { Text("Выдать Plus") }
            Button(onClick = {
                scope.launch { try { val result = KayroApi.grantGrims(authToken, badgeTarget.trim(), grimsTargetAmount.toInt()); Toast.makeText(context, "Начислено Grims. Новый баланс: " + result.optInt("balance"), Toast.LENGTH_LONG).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось начислить Grims", Toast.LENGTH_LONG).show() } }
            }, enabled = badgeTarget.matches(Regex("KM-[A-Z0-9]{8}")) && (grimsTargetAmount.toIntOrNull() ?: 0) > 0) { Text("Начислить Grims") }
        } },
        dismissButton = { TextButton(onClick = { badgeManagerOpen = false }) { Text("Закрыть") } }
    )

    if (banDialogOpen && isAdmin && openedUser != null) AlertDialog(
        onDismissRequest = { banDialogOpen = false; banReasonInput = "" },
        title = { Text("Заблокировать аккаунт") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Пользователь: @" + openedUser!!.optString("username"), color = Muted, fontSize = 12.sp)
            OutlinedTextField(value = banReasonInput, onValueChange = { banReasonInput = it.take(1000) }, modifier = Modifier.fillMaxWidth(), label = { Text("Причина блокировки") }, minLines = 3)
        } },
        confirmButton = { Button(enabled = banReasonInput.isNotBlank(), onClick = {
            val target = openedUser?.optString("id").orEmpty()
            scope.launch { try { KayroApi.banUser(authToken, target, banReasonInput.trim()); banDialogOpen = false; showUserProfile = false; Toast.makeText(context, "Аккаунт заблокирован", Toast.LENGTH_SHORT).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось заблокировать аккаунт", Toast.LENGTH_LONG).show() } }
        }) { Text("Заблокировать") } },
        dismissButton = { TextButton(onClick = { banDialogOpen = false; banReasonInput = "" }) { Text("Отмена") } }
    )
    if (appealDialogOpen) AlertDialog(
        onDismissRequest = { appealDialogOpen = false },
        title = { Text("Апелляция") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Опиши, почему блокировку нужно пересмотреть. Обращение поступит владельцу KayroMess.", color = Muted, fontSize = 12.sp)
            OutlinedTextField(value = appealText, onValueChange = { appealText = it.take(2000) }, modifier = Modifier.fillMaxWidth(), minLines = 4, label = { Text("Текст апелляции") })
        } },
        confirmButton = { Button(enabled = appealText.isNotBlank(), onClick = { scope.launch { try { KayroApi.submitAppeal(authToken, appealText.trim()); appealDialogOpen = false; appealText = ""; Toast.makeText(context, "Апелляция отправлена владельцу", Toast.LENGTH_LONG).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось отправить апелляцию", Toast.LENGTH_LONG).show() } } }) { Text("Отправить") } },
        dismissButton = { TextButton(onClick = { appealDialogOpen = false }) { Text("Отмена") } }
    )
    if (appealInboxOpen && isAdmin) AppealInboxDialog(
        items = appealItems ?: JSONArray(),
        onDismiss = { appealInboxOpen = false },
        onDecision = { id, decision -> scope.launch { try { KayroApi.resolveAppeal(authToken, id, decision); appealItems = KayroApi.adminAppeals(authToken).optJSONArray("items") ?: JSONArray(); Toast.makeText(context, if (decision == "unban") "Аккаунт разблокирован" else "Апелляция отклонена", Toast.LENGTH_SHORT).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось обработать апелляцию", Toast.LENGTH_LONG).show() } } }
    )
    if (badgeInfo.isNotBlank()) AlertDialog(
        onDismissRequest = { badgeInfo = "" },
        title = { Text("Подтверждённый статус") },
        text = { Text(badgeInfo, color = Muted) },
        confirmButton = { TextButton(onClick = { badgeInfo = "" }) { Text("Понятно") } }
    )
    if (numberDialog && isAdmin) InternalNumberDialog(internalNumber, onDismiss = { numberDialog = false }, onChoose = { chosen ->
        scope.launch {
            try {
                val result = KayroApi.chooseInternalNumber(authToken, chosen)
                internalNumber = result.optJSONObject("user")?.optString("internal_number", chosen) ?: chosen
                numberDialog = false
                Toast.makeText(context, "Внутренний номер сохранён", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Не удалось занять номер", Toast.LENGTH_LONG).show()
            }
        }
    })
    if (callDemoOpen) CallDemoDialog(onDismiss = { callDemoOpen = false })

    if (adminNewsOpen && isAdmin) NewsComposeDialog(
        error = adminNewsError,
        onDismiss = { adminNewsOpen = false; adminNewsError = "" },
        onPublish = { title, body ->
            scope.launch {
                try {
                    KayroApi.publishNews(authToken, title, body)
                    adminNewsOpen = false
                    adminNewsError = ""
                } catch (e: Exception) {
                    adminNewsError = e.message ?: "Не удалось опубликовать новость"
                }
            }
        }
    )

    if (profileEdit) ProfileEditDialog(profileName, profileUsername, profileBio, onDismiss = { profileEdit = false }) { n, u, b ->
        profileName = n; profileUsername = u.removePrefix("@"); profileBio = b
        prefs.edit().putString("name", n).putString("username", profileUsername).putString("bio", b).apply()
        profileEdit = false
        scope.launch {
            try { KayroApi.updateProfile(authToken, n, prefs.getString("surname", "") ?: "", profileUsername, profileAvatar, nicknamePhoto, profileBannerUrl, profileBannerType); Toast.makeText(context, "Профиль обновлён", Toast.LENGTH_SHORT).show() }
            catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось обновить профиль на сервере", Toast.LENGTH_LONG).show() }
        }
    }

    if (stickerPanel) StickerPickerSheet(onDismiss = { stickerPanel = false }, onPick = { sticker ->
        val target = chats.firstOrNull { it.id == activeId }
        if (target != null) {
            val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            persist(chats.map { c -> if (c.id == target.id) c.copy(messages = c.messages + KMMessage(System.currentTimeMillis(), sticker, true, now, replyToId = replyToId, mediaType = "sticker", replyPreview = c.messages.firstOrNull { it.id == replyToId }?.text?.take(90) ?: "")) else c })
            replyToId = null
        }
        stickerPanel = false
    })
}

@Composable
private fun BottomNavBar(currentTab: String, onTab: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xDD303034), Color(0xCC17171B), Color(0xDD303034))))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(30.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("Чаты" to "chat_bubble", "Звонки" to "call_history", "Профиль" to "profile").forEach { (label, icon) ->
            val selected = currentTab == label
            val iconScale by animateFloatAsState(targetValue = if (selected) 1.08f else 1f, animationSpec = tween(220), label = "nav-icon-$label")
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                    .background(if (selected) Color(0xFFF4F4F5) else Color.Transparent)
                    .clickable { onTab(label) }.padding(horizontal = 9.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.graphicsLayer(scaleX = iconScale, scaleY = iconScale)) { SpriteOrText(icon, if (label == "Звонки") "⌕" else "•", 20, tint = if (selected) Color(0xFF111114) else Color.White.copy(alpha = 0.78f)) }
                if (selected) { Spacer(Modifier.width(7.dp)); Text(localized(label), fontSize = 11.sp, color = Color(0xFF111114), fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun MainListPage(title: String, items: List<KMChat>, onOpen: (KMChat) -> Unit, onCreate: () -> Unit, search: String = "", onSearch: (String) -> Unit = {}, showSearch: Boolean = false, statusLine: String = "Официальные чаты KayroMess", onContacts: () -> Unit = {}, onChannels: () -> Unit = {}, onLongPress: (KMChat) -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF28282D), Color(0xFF101013), Color(0xFF070708)), radius = 1050f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(localized(title), fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color.White); Text(localized(statusLine), fontSize = 12.sp, color = Color(0xFF9A9AA2)) }
            if (showSearch) {
                TextButton(onClick = onContacts) { SpriteOrText("add_contact", "＋", 18, tint = Color.White) }
                TextButton(onClick = onChannels) { SpriteOrText("channel_broadcast", "◉", 18, tint = Color.White) }
            }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.13f)).border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape).clickable { onCreate() }, Alignment.Center) { SpriteOrText("compose_new_chat", "+", 22, tint = Color.White) }
        }
        if (showSearch) TextField(value = search, onValueChange = onSearch, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(54.dp), placeholder = { Text(localized("Поиск"), color = Muted) }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = TextFieldDefaults.colors(focusedContainerColor = SurfaceWhite, unfocusedContainerColor = SurfaceWhite, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        if (items.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(localized("Пока здесь пусто"), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(6.dp)); Text(localized("Создай чат, группу или канал"), color = Muted, fontSize = 13.sp); Spacer(Modifier.height(16.dp)); Button(onClick = onCreate, shape = RoundedCornerShape(14.dp)) { Text(localized("Создать")) } } }
        else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) { items(items, key = { it.id }) { chat -> ChatRow(chat, onClick = { onOpen(chat) }, onLongPress = { onLongPress(chat) }) } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(chat: KMChat, onClick: () -> Unit, onLongPress: () -> Unit = {}) {
    val avatarBitmap = remember(chat.avatar) { decodeAvatar(chat.avatar) }
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongPress).background(Color(0x332D2D32)).padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        if (avatarBitmap != null) Image(avatarBitmap, contentDescription = "Аватар", modifier = Modifier.size(51.dp).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Box(Modifier.size(51.dp).clip(CircleShape).background(PaleAccent), Alignment.Center) { Text(chat.title.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold, fontSize = 19.sp) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { Text(chat.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(chat.messages.lastOrNull()?.let { if (it.mediaType.isNotBlank()) "Вложение" else it.text } ?: chat.subtitle.ifBlank { chat.kind }, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        chat.messages.lastOrNull()?.let { Text(it.time, color = Muted, fontSize = 11.sp) }
    }
    HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.6.dp, modifier = Modifier.padding(start = 82.dp))
}

@Composable
private fun CallsPage(onOpenChat: (KMChat) -> Unit, onCall: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF29292E), Color(0xFF101013), Color(0xFF070708)), radius = 1000f)).padding(horizontal = 22.dp)) {
        Text("Звонки", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        Text("Недавние вызовы", color = Color(0xFF9A9AA2), fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(78.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)).border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape), Alignment.Center) { SpriteOrText("call_history", "⌕", 34, tint = Color.White) }
            Spacer(Modifier.height(16.dp))
            Text("Звонков пока нет", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Здесь будут отображаться недавние вызовы KayroMess.", color = Color(0xFF92929A), fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
            Spacer(Modifier.height(18.dp))
            OutlinedButton(onClick = onCall, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("Проверить экран звонка") }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ContactsPage(contacts: List<KMChat>, onOpen: (KMChat) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Page)) {
        Row(Modifier.fillMaxWidth().background(SurfaceWhite).padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(localized("Контакты"), Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Ink)
            Button(onClick = onAdd, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { Text(localized("Добавить")) }
        }
        if (contacts.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(localized("Контактов пока нет"), color = Ink, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp)); Text("Добавь пользователя по его KayroMess ID", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp)); Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) { Text(localized("Добавить контакт")) }
            }
        } else LazyColumn { items(contacts, key = { it.id }) { ChatRow(it, onClick = { onOpen(it) }) } }
    }
}

@Composable
private fun ProfilePage(name: String, username: String, bio: String, avatar: String, nicknamePhoto: String, bannerUrl: String, bannerType: String, userId: String, isAdmin: Boolean, serverConnected: Boolean, developerBadge: Boolean, partnerBadge: Boolean, internalNumber: String, hasSubscription: Boolean, language: String, onCopyId: () -> Unit, onEdit: () -> Unit, onAvatarClick: () -> Unit, onNicknamePhotoClick: () -> Unit, onBannerClick: () -> Unit, onShowNumber: () -> Unit, onPublishNews: () -> Unit, onManageBadges: () -> Unit, onAppeals: () -> Unit, onBadgeInfo: (String) -> Unit, onOptionClick: (String) -> Unit) {
    val avatarBitmap = remember(avatar) { decodeAvatar(avatar) }
    val nicknamePhotoBitmap = remember(nicknamePhoto) { decodeAvatar(nicknamePhoto) }
    Column(Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState())) {
        Text(localized("Профиль"), Modifier.padding(start = 20.dp, top = 22.dp, bottom = 18.dp), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Ink)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 560.dp).clip(RoundedCornerShape(28.dp))
                .background(if (darkPalette) Color(0xFF202C40) else Color(0xFFF7F8FF))
                .border(1.dp, if (darkPalette) Color(0xFF46516A) else Color(0xFFFFFFFF), RoundedCornerShape(28.dp))
        ) {
            ProfileCoverBackground(bannerUrl, bannerType, Modifier.matchParentSize(), onBannerClick)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onBannerClick, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp)) {
                        Text(if (bannerUrl.isBlank()) "Добавить обложку Plus" else "Изменить обложку", fontSize = 11.sp, color = Accent)
                    }
                }
                Box(Modifier.size(82.dp).clip(CircleShape).background(PaleAccent).clickable { onAvatarClick() }, Alignment.Center) {
                    if (avatarBitmap != null) Image(avatarBitmap, contentDescription = "Аватар профиля", modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    else Image(painterResource(R.drawable.kayromess_raven_avatar), contentDescription = "Аватар KayroMess с вороном", modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                TextButton(onClick = onAvatarClick) { Text(localized("Изменить аватар")) }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (nicknamePhotoBitmap != null) Image(nicknamePhotoBitmap, contentDescription = "Фотография возле ника", modifier = Modifier.size(24.dp).clip(CircleShape).clickable { onNicknamePhotoClick() }, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Text(name, fontSize = 19.sp, color = Ink, fontWeight = FontWeight.Bold)
                    Box(Modifier.size(24.dp).clip(CircleShape).clickable { onNicknamePhotoClick() }.background(PaleAccent), Alignment.Center) { SpriteOrText("edit_profile", "+", 13, tint = Accent) }
                    if (hasSubscription) Text("✦ PLUS", color = Color(0xFFC9B7FF), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF57458B).copy(alpha = 0.35f)).padding(horizontal = 6.dp, vertical = 3.dp))
                    if (developerBadge) Box(Modifier.clickable { onBadgeInfo("Разработчик KayroMess. Значок подтверждает официальный статус разработчика проекта.") }) { BadgeMark("dev") }
                    if (partnerBadge) Box(Modifier.clickable { onBadgeInfo("Партнёр KayroMess. Значок подтверждает официальный статус партнёра проекта.") }) { BadgeMark("partner") }
                }
                TextButton(onClick = onNicknamePhotoClick, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Text(if (nicknamePhotoBitmap == null) "Добавить фото возле ника" else "Изменить фото возле ника", fontSize = 11.sp) }
                Text("@$username", color = Accent, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                PlusProfileBanner(hasSubscription = hasSubscription, onClick = { onOptionClick("KayroMess Plus") })
                if (bio.isNotBlank()) Text(bio, color = Ink, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
                Spacer(Modifier.height(14.dp))
                Surface(color = Color(0xB8090D16), contentColor = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Ваш KayroMess ID", color = Color(0xFFB8C0D0), fontSize = 11.sp); Text(userId, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        TextButton(onClick = onCopyId) { Text("Копировать") }
                    }
                }
                Text(if (serverConnected) "Твой ID доступен для поиска и добавления контактов." else "Поиск пользователей станет доступен после подключения сервера.", color = if (darkPalette) Color(0xFFBAC3D3) else Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp))
                Spacer(Modifier.height(10.dp))
                Surface(color = Color(0xB8090D16), contentColor = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().then(if (isAdmin) Modifier.clickable { onShowNumber() } else Modifier)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(localized("Внутренний номер KayroMess"), color = Color(0xFFB8C0D0), fontSize = 11.sp)
                            Text(if (internalNumber.isBlank()) "Номер ещё не назначен" else internalNumber, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        }
                        if (isAdmin) TextButton(onClick = onShowNumber) { Text(if (internalNumber.isBlank()) "Назначить номер" else "Изменить номер") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(color = if (hasSubscription) Color(0xAA263B49) else Color(0xB8090D16), contentColor = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, if (hasSubscription) Color(0xFFB7A2FF).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))) {
                    Column(Modifier.padding(14.dp)) {
                        Text(if (hasSubscription) "KAYROMESS PLUS  ·  АКТИВНА" else "KAYROMESS PLUS", color = if (hasSubscription) Color(0xFFE0D4FF) else Color.White, fontWeight = FontWeight.Bold)
                        Text(if (hasSubscription) "Расширенные возможности и оформление профиля включены." else "Открой дополнительные возможности своего профиля.", color = Color(0xFFB8C0D0), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onEdit, shape = RoundedCornerShape(12.dp)) { SpriteOrText("edit_profile", "✎", 17); Spacer(Modifier.width(7.dp)); Text("Изменить профиль") }
                if (isAdmin) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onManageBadges, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) { Text("ПАНЕЛЬ РАЗРАБОТЧИКА") }
                    Text("Права владельца подтверждены сервером", color = if (darkPalette) Color(0xFFB8C0D0) else Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onPublishNews, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Опубликовать новость") }
                    Spacer(Modifier.height(7.dp))
                    OutlinedButton(onClick = onAppeals, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("Центр апелляций") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.background(SurfaceWhite).fillMaxWidth().padding(horizontal = 18.dp)) {
            ProfileItem("account_security", "Безопасность", "Защита приложения") { onOptionClick("Безопасность") }
            ProfileItem("notification_bell_filled", "Уведомления", "Настройки уведомлений") { onOptionClick("Уведомления") }
            ProfileItem("privacy_shield", "Конфиденциальность", "Видимость данных") { onOptionClick("Конфиденциальность") }
            ProfileItem("appearance_theme", "Оформление", "Тема приложения") { onOptionClick("Оформление") }
            ProfileItem("language_globe", localized("Язык"), when (language) { "en" -> "English"; "uk" -> "Українська"; "be" -> "Беларуская"; else -> "Русский" }) { onOptionClick("Язык") }
            ProfileItem("gift", "Kayro Coins", "Внутренние подарки") { onOptionClick("Kayro Coins") }
            ProfileItem("about_info", "О приложении", "KayroMess") { onOptionClick("О приложении") }
        }
    }
}

@Composable
private fun ProfileCoverBackground(url: String, type: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(modifier.clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF202A3E), Color(0xFF121925), Color(0xFF29354A)))).clickable(onClick = onClick)) {
        if (url.isNotBlank() && (type == "image" || type == "gif")) {
            var bitmap by remember(url) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
            LaunchedEffect(url) {
                bitmap = withContext(Dispatchers.IO) {
                    try { URL(url).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (_: Exception) { null }
                }
            }
            if (bitmap != null) Image(bitmap!!, contentDescription = "Обложка профиля", modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        } else if (url.isNotBlank() && type == "video") {
            AndroidView(
                factory = { ctx -> VideoView(ctx).apply {
                    setVideoURI(Uri.parse(url))
                    setOnPreparedListener { player -> player.isLooping = true; player.setVolume(0f, 0f); start() }
                } },
                modifier = Modifier.fillMaxSize(),
                update = { view -> if (!view.isPlaying) view.start() }
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF252C43), Color(0xFF121925), Color(0xFF25344A)))))
        }
        Box(Modifier.fillMaxSize().background(Color(0x44070B14)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x11000000), Color(0x55000000)))))
    }
}

@Composable
private fun PlusProfileBanner(hasSubscription: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF292342), Color(0xFF202D43), Color(0xFF263B49))))
            .border(1.dp, Color(0xFFB7A2FF).copy(alpha = 0.38f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.10f)), Alignment.Center) {
            Text("✦", color = Color(0xFFD8C9FF), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (hasSubscription) "KAYROMESS PLUS АКТИВЕН" else "KAYROMESS PLUS", color = Color(0xFFF0EAFE), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(if (hasSubscription) "Преимущества доступны в профиле" else "Открой дополнительные возможности", color = Color(0xFFC1C5D2), fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            Text("Профиль · оформление · функции Plus", color = Color(0xFFB9A8F5), fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
        }
        Text(if (hasSubscription) "Открыть" else "Подробнее", color = Color(0xFFE0D6FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}


@Composable
private fun ProfileCoverBanner(url: String, type: String, hasSubscription: Boolean, onClick: () -> Unit, editable: Boolean = true) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().height(132.dp).clip(shape).border(1.dp, Color.White.copy(alpha = 0.18f), shape)) {
        ProfileCoverBackground(url, type, Modifier.matchParentSize(), onClick = onClick)
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC080B12))))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (url.isNotBlank()) "ОБЛОЖКА ПРОФИЛЯ" else "KAYROMESS PLUS", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(if (!editable) "Фото или видео профиля" else if (hasSubscription) "Фото или видео · видят посетители профиля" else "Баннер доступен с подпиской Plus", color = Color.White.copy(alpha = 0.78f), fontSize = 10.sp)
            }
            if (editable) Text(if (url.isNotBlank()) "Изменить" else "Добавить", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun UserProfilePage(authToken: String, user: JSONObject, online: Boolean, lastSeen: Long, isAdmin: Boolean, onModerate: () -> Unit, onGift: () -> Unit, onBack: () -> Unit) {
    var selectedProfileTab by rememberSaveable(user.optString("id")) { mutableStateOf("profile") }
    var giftItems by remember(user.optString("id")) { mutableStateOf(listOf<JSONObject>()) }
    var selectedGift by remember { mutableStateOf<JSONObject?>(null) }
    var selectedUsername by remember { mutableStateOf("") }
    val collectibleNames = remember(user.optString("id")) {
        val array = user.optJSONArray("collectible_usernames") ?: JSONArray()
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }
    LaunchedEffect(authToken, user.optString("id")) {
        try {
            val response = KayroApi.giftsForUser(authToken, user.optString("id")).optJSONArray("items") ?: JSONArray()
            giftItems = (0 until response.length()).map { response.getJSONObject(it) }
        } catch (_: Exception) { giftItems = emptyList() }
    }
    val clipboard = LocalClipboardManager.current
    val avatar = remember(user.optString("avatar")) { decodeAvatar(user.optString("avatar")) }
    val nicknamePhoto = remember(user.optString("nickname_photo")) { decodeAvatar(user.optString("nickname_photo")) }
    val fullName = listOf(user.optString("name"), user.optString("surname")).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }
    val internalNumber = user.optString("internal_number")
    val userId = user.optString("id")
    val status = if (online) "В сети" else if (lastSeen > 0) "Был(а) в сети " + SimpleDateFormat("dd.MM.yyyy в HH:mm", Locale.getDefault()).format(Date(lastSeen * 1000L)) else "Время посещения неизвестно"
    Column(Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().background(SurfaceWhite).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable { onBack() }.padding(horizontal = 8.dp), color = Ink, fontSize = 30.sp)
            Text("Профиль", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (isAdmin && userId.isNotBlank()) TextButton(onClick = onModerate) { Text("⋯", fontSize = 25.sp, color = Ink) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("profile" to "Профиль", "gifts" to "Подарки ${giftItems.size}").forEach { (key, label) ->
                val selected = selectedProfileTab == key
                Text(label, Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (selected) Accent.copy(alpha = 0.2f) else SurfaceWhite).clickable { selectedProfileTab = key }.padding(vertical = 11.dp), color = if (selected) Accent else Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.SemiBold)
            }
        }
        if (selectedProfileTab == "profile") {
            Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ProfileCoverBanner(user.optString("banner_url"), user.optString("banner_type"), user.optBoolean("has_subscription"), {}, editable = false)
                Spacer(Modifier.height(16.dp))
                Box(Modifier.size(104.dp), Alignment.BottomEnd) {
                    if (avatar != null) Image(avatar, contentDescription = "Аватар пользователя", modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    else Box(Modifier.fillMaxSize().clip(CircleShape).background(PaleAccent), Alignment.Center) { Text(fullName.take(1).uppercase(), color = Accent, fontSize = 36.sp, fontWeight = FontWeight.Bold) }
                    if (online) Box(Modifier.size(18.dp).clip(CircleShape).background(Color(0xFF25B66A)).border(2.dp, SurfaceWhite, CircleShape))
                }
                Spacer(Modifier.height(15.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (nicknamePhoto != null) Image(nicknamePhoto, contentDescription = "Фотография возле ника", modifier = Modifier.size(24.dp).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Text(fullName, color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    if (user.optBoolean("has_subscription")) Text("✦ PLUS", color = Color(0xFFC9B7FF), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF57458B).copy(alpha = 0.35f)).padding(horizontal = 6.dp, vertical = 3.dp))
                    if (user.optBoolean("developer_badge")) BadgeMark("dev")
                    if (user.optBoolean("partner_badge")) BadgeMark("partner")
                }
                Text("@${user.optString("username")}", color = Accent, fontSize = 14.sp, textDecoration = TextDecoration.Underline)
                if (collectibleNames.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF8C75E8).copy(alpha = 0.10f),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB9A0FF).copy(alpha = 0.30f))
                    ) {
                        Column(Modifier.padding(13.dp)) {
                            Text("КОЛЛЕКЦИОННЫЕ USERNAME", color = Color(0xFFB9A0FF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("Дополнительные имена профиля", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                            collectibleNames.forEach { name ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedUsername = name }
                                        .padding(vertical = 7.dp, horizontal = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("@$name", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text("КОЛЛЕКЦИОННЫЙ  ›", color = Color(0xFFB9A0FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Text(status, color = if (online) Color(0xFF229B5B) else Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(10.dp))
                Button(onClick = onGift, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Подарить", color = Color.White) }
                if (user.optString("bio").isNotBlank()) Text(user.optString("bio"), color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 15.dp))
                Spacer(Modifier.height(20.dp))
                Surface(color = Page, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("KayroMess ID", color = Muted, fontSize = 11.sp)
                                Text(userId, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { clipboard.setText(AnnotatedString(userId)) }) { Text("Копировать", color = Accent) }
                        }
                        Divider(color = Muted.copy(alpha = 0.18f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Публичный номер KayroMess", color = Muted, fontSize = 11.sp)
                                Text(internalNumber.ifBlank { "Номер не назначен" }, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                            }
                            if (internalNumber.isNotBlank()) TextButton(onClick = { clipboard.setText(AnnotatedString(internalNumber)) }) { Text("Копировать", color = Accent) }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Коллекция подарков", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Подарки, которые владелец оставил видимыми в профиле.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                if (giftItems.isEmpty()) Text("Пока нет открытых подарков", color = Muted, modifier = Modifier.padding(top = 14.dp))
                giftItems.forEach { item ->
                    Card(Modifier.fillMaxWidth().padding(top = 9.dp).clickable { selectedGift = item }, colors = CardDefaults.cardColors(containerColor = if (darkPalette) Color(0xFF1B2638) else Color.White), shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GiftArtwork(item.optString("gift_key"), Modifier.size(72.dp))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(item.optString("title"), color = Ink, fontWeight = FontWeight.Bold)
                                Text(item.optString("description"), color = Muted, fontSize = 11.sp)
                                Text("Открыть предмет", color = Accent, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    selectedGift?.let { gift ->
        AlertDialog(onDismissRequest = { selectedGift = null }, title = { Text(gift.optString("title")) },
            text = { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GiftArtwork(gift.optString("gift_key"), Modifier.size(140.dp))
                Text(gift.optString("description"), color = Muted, modifier = Modifier.padding(top = 12.dp))
            } },
            confirmButton = { TextButton(onClick = { selectedGift = null; onGift() }) { Text("Подарить такой") } },
            dismissButton = { TextButton(onClick = { selectedGift = null }) { Text("Закрыть") } })
    }
    if (selectedUsername.isNotBlank()) AlertDialog(onDismissRequest = { selectedUsername = "" },
        title = { Text("Коллекционный username") },
        text = { Text("@$selectedUsername закреплён за этим аккаунтом как коллекционное имя.") },
        confirmButton = { TextButton(onClick = { clipboard.setText(AnnotatedString("@$selectedUsername")); selectedUsername = "" }) { Text("Копировать") } },
        dismissButton = { TextButton(onClick = { selectedUsername = "" }) { Text("Закрыть") } })
}

@Composable
private fun EconomyPage(authToken: String, recipientId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var balance by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf(listOf<JSONObject>()) }
    var gifts by remember { mutableStateOf(listOf<JSONObject>()) }
    var names by remember { mutableStateOf(listOf<String>()) }
    var username by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    suspend fun refresh() {
        val economy = KayroApi.economy(authToken)
        balance = economy.optInt("balance")
        val items = economy.optJSONArray("catalog") ?: JSONArray()
        catalog = (0 until items.length()).map { items.getJSONObject(it) }
        val owned = KayroApi.myGifts(authToken).optJSONArray("items") ?: JSONArray()
        gifts = (0 until owned.length()).map { owned.getJSONObject(it) }
        val collected = KayroApi.collectibleUsernames(authToken).optJSONArray("items") ?: JSONArray()
        names = (0 until collected.length()).map { collected.getJSONObject(it).optString("username") }
    }
    LaunchedEffect(authToken) {
        try { refresh() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось загрузить Grims", Toast.LENGTH_LONG).show() }
        loading = false
    }
    Column(Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(end = 12.dp), color = Ink, fontSize = 30.sp)
            Text("Grims", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("$balance G", color = Color(0xFFB9A0FF), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text("Внутренняя валюта KayroMess", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
        if (loading) CircularProgressIndicator(color = Accent)
        Text("Подарки", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        if (recipientId.isNotBlank()) Text("Получатель: $recipientId", color = Accent, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
        catalog.forEach { gift ->
            val key = gift.optString("gift_key")
            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = if (darkPalette) Color(0xFF1B2638) else Color.White), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    GiftArtwork(key, Modifier.size(76.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(gift.optString("title"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(gift.optString("description"), color = Muted, fontSize = 11.sp)
                        Text(gift.optInt("price").toString() + " Grims", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    }
                    if (recipientId.isNotBlank()) Button(enabled = !busy, onClick = {
                        busy = true
                        scope.launch {
                            try { KayroApi.sendGift(authToken, recipientId, key); refresh(); Toast.makeText(context, "Подарок отправлен", Toast.LENGTH_SHORT).show(); onBack() }
                            catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось отправить подарок", Toast.LENGTH_LONG).show() }
                            busy = false
                        }
                    }) { Text("Отправить") }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Моя коллекция", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        if (gifts.isEmpty()) Text("Пока нет подарков. Полученные подарки появятся здесь.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp))
        gifts.forEach { gift ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = if (darkPalette) Color(0xFF1B2638) else Color.White)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    GiftArtwork(gift.optString("gift_key"), Modifier.size(58.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(gift.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(if (gift.optBoolean("hidden")) "Скрыт в профиле" else "Виден в профиле", color = Muted, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        TextButton(onClick = {
                            scope.launch { try { KayroApi.hideGift(authToken, gift.optLong("id"), !gift.optBoolean("hidden")); refresh() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Ошибка", Toast.LENGTH_SHORT).show() } }
                        }) { Text(if (gift.optBoolean("hidden")) "Показать" else "Скрыть") }
                        TextButton(onClick = {
                            scope.launch { try { val result = KayroApi.sellGift(authToken, gift.optLong("id")); refresh(); Toast.makeText(context, "Продано: +" + result.optInt("payout") + " Grims", Toast.LENGTH_LONG).show() } catch (e: Exception) { Toast.makeText(context, e.message ?: "Ошибка продажи", Toast.LENGTH_SHORT).show() } }
                        }) { Text("Продать", color = Color(0xFFCE8A72)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Коллекционные username", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("Закрепи дополнительное свободное имя за аккаунтом. Стоимость — 100 Grims.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(value = username, onValueChange = { username = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("username") }, leadingIcon = { Text("@") })
        Button(enabled = !busy && username.length >= 4, onClick = {
            busy = true
            scope.launch {
                try { KayroApi.buyCollectibleUsername(authToken, username); username = ""; refresh(); Toast.makeText(context, "Username добавлен в коллекцию", Toast.LENGTH_SHORT).show() }
                catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось купить username", Toast.LENGTH_LONG).show() }
                busy = false
            }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Закрепить за 100 Grims") }
        names.forEach { Text("@" + it + "  ·  коллекционный", color = Accent, modifier = Modifier.padding(top = 7.dp)) }
    }
}

@Composable
private fun GiftArtwork(giftKey: String, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "gift-art-$giftKey")
    val bob by transition.animateFloat(-3f, 3f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "gift-bob")
    Box(modifier.graphicsLayer { translationY = bob }.clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(if (giftKey == "plush") listOf(Color(0xFF8A6DAB), Color(0xFF382E57)) else listOf(Color(0xFF4E91A8), Color(0xFF172F4C)))), Alignment.Center) {
        if (giftKey == "plush") {
            Box(Modifier.size(43.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFF0D6C5), Color(0xFFB98578)))), Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(2) { Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF29232A))) } }
            }
            Box(Modifier.offset(y = 18.dp).size(30.dp, 18.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFB98578)))
            Row(Modifier.offset(y = (-25).dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) { repeat(2) { Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFE6C5B3))) } }
        } else {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFFE9F6FF), Color(0xFF70C8D9), Color(0xFF32718C)))).border(1.dp, Color.White.copy(alpha = .65f), RoundedCornerShape(10.dp)))
            Box(Modifier.size(54.dp).border(1.dp, Color(0xFFBFEFFF).copy(alpha = .75f), CircleShape))
            Box(Modifier.offset(x = 22.dp, y = (-19).dp).size(7.dp).clip(CircleShape).background(Color(0xFFE8F6FF)))
        }
    }
}

@Composable
private fun NotificationCenterPage(authToken: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(listOf<JSONObject>()) }
    LaunchedEffect(authToken) {
        try {
            val array = KayroApi.notifications(authToken).optJSONArray("items") ?: JSONArray()
            items = (0 until array.length()).map { array.getJSONObject(it) }
            val ids = JSONArray()
            items.filter { it.optLong("read_at") == 0L }.forEach { ids.put(it.optLong("id")) }
            if (ids.length() > 0) KayroApi.markNotificationsRead(authToken, ids)
        } catch (e: Exception) { Toast.makeText(context, e.message ?: "Не удалось загрузить уведомления", Toast.LENGTH_SHORT).show() }
    }
    Column(Modifier.fillMaxSize().background(Page).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable(onClick = onBack).padding(end = 12.dp), color = Ink, fontSize = 30.sp)
            Text("Уведомления", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        if (items.isEmpty()) Text("Пока уведомлений нет", color = Muted, modifier = Modifier.padding(top = 20.dp))
        items.forEach { item ->
            Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = if (darkPalette) Color(0xFF1B2638) else Color.White)) {
                Column(Modifier.padding(14.dp)) {
                    Text(item.optString("title"), color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(item.optString("body"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

    }
}

@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing-dots")
    val a by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "typing-a")
    val b by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420, delayMillis = 130), RepeatMode.Reverse), label = "typing-b")
    val c by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420, delayMillis = 260), RepeatMode.Reverse), label = "typing-c")
    Row(Modifier.padding(start = 68.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(localized("печатает…"), color = Accent, fontSize = 11.sp)
        listOf(a, b, c).forEach { alpha ->
            Box(Modifier.size(5.dp).graphicsLayer(alpha = alpha).clip(CircleShape).background(Accent))
        }
    }
}

@Composable
private fun InternalNumberDialog(number: String, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val countryCodes = listOf(
        "+1" to "США / Канада", "+7" to "Россия / Казахстан", "+20" to "Египет",
        "+27" to "ЮАР", "+30" to "Греция", "+31" to "Нидерланды", "+32" to "Бельгия",
        "+33" to "Франция", "+34" to "Испания", "+36" to "Венгрия", "+39" to "Италия",
        "+40" to "Румыния", "+41" to "Швейцария", "+43" to "Австрия", "+44" to "Великобритания",
        "+45" to "Дания", "+46" to "Швеция", "+47" to "Норвегия", "+48" to "Польша",
        "+49" to "Германия", "+52" to "Мексика", "+55" to "Бразилия", "+61" to "Австралия",
        "+62" to "Индонезия", "+63" to "Филиппины", "+64" to "Новая Зеландия",
        "+81" to "Япония", "+82" to "Южная Корея", "+90" to "Турция", "+91" to "Индия",
        "+351" to "Португалия", "+353" to "Ирландия", "+358" to "Финляндия", "+380" to "Украина"
    )
    val existingCode = countryCodes.firstOrNull { number.startsWith(it.first) }
    var countryCode by remember(number) { mutableStateOf(existingCode?.first ?: "+33") }
    var value by remember(number) { mutableStateOf(if (existingCode != null) number.removePrefix(existingCode.first).takeLast(9) else number.filter(Char::isDigit).takeLast(9)) }
    var shown by remember { mutableStateOf(number.ifBlank { countryCode + "000000000" }) }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(number) {
        if (number.isNotBlank()) {
            repeat(14) {
                shown = countryCode + (1..9).map { ('0'..'9').random() }.joinToString("")
                delay(35)
            }
            shown = number
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Номер KayroMess") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Выбери международный код страны и 9 цифр. Это публичный номер внутри KayroMess, он не является телефонной SIM-картой.", color = Muted, fontSize = 12.sp)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                        Text(countryCode + "  ·  " + (countryCodes.firstOrNull { it.first == countryCode }?.second ?: "Код страны"))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp).background(SurfaceWhite)) {
                        countryCodes.forEach { item ->
                            DropdownMenuItem(text = { Text(item.first + "  " + item.second, color = Ink) }, onClick = { countryCode = item.first; expanded = false; error = "" })
                        }
                    }
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.filter(Char::isDigit).take(9); error = "" },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("9 цифр после кода страны") },
                    prefix = { Text(countryCode, color = Accent, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp)
                )
                if (error.isNotBlank()) Text(error, color = Color(0xFFD64B55), fontSize = 11.sp)
                if (number.isNotBlank()) {
                    Text("Текущий номер", color = Muted, fontSize = 11.sp)
                    AnimatedContent(targetState = shown, transitionSpec = { fadeIn(tween(100)) togetherWith fadeOut(tween(70)) }, label = "number-reveal") {
                        Text(it, color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (value.length == 9) onChoose(countryCode + value) else error = "Укажи ровно 9 цифр после кода страны." }, enabled = value.length == 9) { Text("Сохранить номер") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun CallDemoDialog(onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf("Голосовой звонок") }
    var started by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localized("Звонок KayroMess — демо")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (started) "Демонстрационный экран вызова открыт." else "Выбери тип демонстрационного вызова.", color = Muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == "Голосовой звонок", onClick = { mode = "Голосовой звонок"; started = false }, label = { Text(localized("Голосовой звонок")) })
                    FilterChip(selected = mode == "Видеозвонок", onClick = { mode = "Видеозвонок"; started = false }, label = { Text("Видео") })
                }
                Surface(color = Page, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(58.dp)) { val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f); drawCircle(Accent.copy(alpha = 0.12f), radius = size.minDimension * 0.48f, center = c); val p = androidx.compose.ui.graphics.Path().apply { moveTo(size.width * 0.32f, size.height * 0.25f); cubicTo(size.width * 0.25f, size.height * 0.30f, size.width * 0.30f, size.height * 0.57f, size.width * 0.48f, size.height * 0.70f); cubicTo(size.width * 0.62f, size.height * 0.82f, size.width * 0.72f, size.height * 0.74f, size.width * 0.75f, size.height * 0.64f); moveTo(size.width * 0.32f, size.height * 0.25f); lineTo(size.width * 0.45f, size.height * 0.20f); lineTo(size.width * 0.55f, size.height * 0.38f); lineTo(size.width * 0.48f, size.height * 0.48f); moveTo(size.width * 0.58f, size.height * 0.57f); lineTo(size.width * 0.69f, size.height * 0.50f); lineTo(size.width * 0.80f, size.height * 0.62f) }; drawPath(p, Accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)) }
                        Text(mode, color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(if (started) "Соединение не подключено — это UI-демо" else "Предпросмотр интерфейса вызова", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { if (started) onDismiss() else started = true }) { Text(if (started) "Завершить" else "Открыть демо") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun BlockedAccountPage(reason: String, onAppeal: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(26.dp), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFF3A2029)), Alignment.Center) { Text("!", color = Color(0xFFFF7887), fontSize = 42.sp, fontWeight = FontWeight.Bold) }
            Text("Аккаунт заблокирован", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Доступ к переписке временно ограничен.", color = Color(0xFF9CA6B7), fontSize = 14.sp)
            Surface(color = Color(0xFF171D29), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(17.dp)) {
                    Text("Причина блокировки", color = Color(0xFF9CA6B7), fontSize = 12.sp)
                    Text(reason.ifBlank { "Причина не указана" }, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 7.dp))
                }
            }
            Button(onClick = onAppeal, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Подать апелляцию") }
            Text("После отправки обращение поступит владельцу KayroMess.", color = Color(0xFF788396), fontSize = 11.sp)
        }
    }
}

@Composable
private fun AppealInboxDialog(items: JSONArray, onDismiss: () -> Unit, onDecision: (Long, String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Центр апелляций") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (items.length() == 0) Text("Апелляций пока нет.", color = Muted)
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    Surface(color = Page, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("@" + item.optString("username") + " · " + item.optString("user_id"), color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(item.optString("message"), color = Ink, fontSize = 13.sp)
                            Text("Статус: " + item.optString("status"), color = Muted, fontSize = 11.sp)
                            if (item.optString("status") == "pending") Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Button(onClick = { onDecision(item.optLong("id"), "unban") }, modifier = Modifier.weight(1f)) { Text("Разблокировать") }
                                OutlinedButton(onClick = { onDecision(item.optLong("id"), "reject") }, modifier = Modifier.weight(1f)) { Text("Отклонить") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
}

@Composable
private fun BadgeMark(type: String) {
    val isDev = type == "dev"
    val tone = if (isDev) Color(0xFFD8B66A) else Color(0xFF4A9FE8)
    Canvas(Modifier.size(21.dp)) {
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.43f
        drawCircle(tone, radius = r, center = c)
        if (isDev) {
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.27f, size.height * 0.52f)
                lineTo(size.width * 0.43f, size.height * 0.67f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
            }
            drawPath(p, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.105f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        } else {
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.5f, size.height * 0.19f)
                lineTo(size.width * 0.61f, size.height * 0.39f)
                lineTo(size.width * 0.83f, size.height * 0.5f)
                lineTo(size.width * 0.61f, size.height * 0.61f)
                lineTo(size.width * 0.5f, size.height * 0.82f)
                lineTo(size.width * 0.39f, size.height * 0.61f)
                lineTo(size.width * 0.17f, size.height * 0.5f)
                lineTo(size.width * 0.39f, size.height * 0.39f)
                close()
            }
            drawPath(p, Color.White)
        }
    }
}

@Composable
private fun MessageDeliveryMark(read: Boolean) {
    val markColor = if (read) Color(0xFF279B79) else Muted
    Canvas(Modifier.size(width = if (read) 19.dp else 11.dp, height = 13.dp)) {
        fun tick(x: Float, color: Color) {
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, size.height * 0.52f)
                lineTo(x + size.width * 0.22f, size.height * 0.76f)
                lineTo(x + size.width * 0.68f, size.height * 0.22f)
            }
            drawPath(p, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
        if (read) {
            tick(size.width * 0.02f, markColor)
            tick(size.width * 0.30f, markColor)
        } else tick(size.width * 0.12f, markColor)
    }
}

@Composable
private fun ProfileItem(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Page), Alignment.Center) { SpriteOrText(icon, "•", 20) }
        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium); Text(subtitle, color = Muted, fontSize = 11.sp) }
        Text("›", color = Muted, fontSize = 22.sp)
    }
    HorizontalDivider(color = Line, thickness = 0.6.dp)
}

@Composable
private fun SettingsPage(title: String, dark: Boolean, securityLock: Boolean, notifications: Boolean, hidePhone: Boolean, hideLastSeen: Boolean, language: String, onBack: () -> Unit, onDark: (Boolean) -> Unit, onSecurity: (Boolean) -> Unit, onNotifications: (Boolean) -> Unit, onHidePhone: (Boolean) -> Unit, onHideLastSeen: (Boolean) -> Unit, onLanguage: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().background(SurfaceWhite).padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable { onBack() }.padding(end = 14.dp), fontSize = 30.sp, color = Ink)
            Text(localized(title), fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        when (title) {
            "Безопасность" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                SettingSwitch("Блокировка приложения", "Локальная настройка. Биометрическая проверка пока не подключена.", securityLock, onSecurity)
                Text("Не используй эту настройку как замену системной блокировке телефона.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
            "Уведомления" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                SettingSwitch("Уведомления приложения", "Сохранение предпочтения уведомлений на устройстве.", notifications, onNotifications)
                Text("Push-уведомления между разными пользователями появятся после подключения сервера.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
            "Конфиденциальность" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                SettingSwitch("Скрывать номер телефона", "Локальная настройка видимости.", hidePhone, onHidePhone)
                SettingSwitch("Скрывать время посещения", "Локальная настройка видимости.", hideLastSeen, onHideLastSeen)
                Text("Пока эти параметры сохраняются в приложении и не передаются другим пользователям.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
            "Оформление" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                SettingChoice("Светлая тема", !dark) { onDark(false) }
                SettingChoice("Тёмная тема", dark) { onDark(true) }
            }
            "Язык" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                Text(localized("Выбери язык интерфейса"), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                SettingChoice("Русский", language == "ru") { onLanguage("ru") }
                SettingChoice("Українська", language == "uk") { onLanguage("uk") }
                SettingChoice("Беларуская", language == "be") { onLanguage("be") }
                SettingChoice("English", language == "en") { onLanguage("en") }
            }
            "KayroMess Plus" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                Text("KAYROMESS PLUS", color = Ink, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text("Подписка расширяет оформление профиля и дополнительные возможности KayroMess. Доступ выдаётся разработчиком.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(14.dp))
                Text("Зона действия: профиль, оформление имени и дополнительные функции приложения. Доступность отдельных возможностей зависит от версии KayroMess.", color = Muted, fontSize = 12.sp)
            }
            "Kayro Coins" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) {
                Text("Kayro Coins", color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Сервер KayroMess: Grims, подарки, коллекция и продажа предметов доступны через подключённый API.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
            "Информация о чате" -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) { Text("Информация о чате", color = Ink, fontWeight = FontWeight.Bold); Text("Профиль чата будет расширен в следующих версиях.", color = Muted, fontSize = 13.sp) }
            else -> Column(Modifier.fillMaxWidth().background(SurfaceWhite).padding(18.dp)) { Text("KayroMess", color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("Версия приложения: ранняя сборка. Чаты и настройки пока хранятся локально на устройстве.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium); Text(subtitle, color = Muted, fontSize = 11.sp) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider(color = Line)
}

@Composable
private fun SettingChoice(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Ink, fontSize = 15.sp)
        RadioButton(selected = selected, onClick = onClick)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatPage(chat: KMChat, draft: String, replyToId: Long?, deletingMessageId: Long?, peerOnline: Boolean, peerTyping: Boolean, onDraft: (String) -> Unit, onBack: () -> Unit, onSend: () -> Unit, onMessageTap: (KMMessage) -> Unit, onQuickReact: (KMMessage) -> Unit, onSwipeReply: (KMMessage) -> Unit, onCancelReply: () -> Unit, onReplyJump: (Long) -> Unit, onPickImage: () -> Unit, onPickVideo: () -> Unit, onPickGif: () -> Unit, onSendVoice: (Uri) -> Unit, onOpenStickers: () -> Unit, onSendSticker: (String) -> Unit, onCallTap: () -> Unit, onTitleTap: () -> Unit, onUsernameClick: (String) -> Unit, onGroupInviteClick: (String) -> Unit) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showAttach by remember { mutableStateOf(false) }
    var highlightedId by remember { mutableStateOf<Long?>(null) }
    val replyMessage = chat.messages.firstOrNull { it.id == replyToId }
    val context = LocalContext.current
    var recording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFile by remember { mutableStateOf<File?>(null) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            try {
                val file = File(context.cacheDir, "kayromess_voice_${System.currentTimeMillis()}.m4a")
                val activeRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
                activeRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                activeRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                activeRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                activeRecorder.setAudioEncodingBitRate(64000)
                activeRecorder.setAudioSamplingRate(44100)
                activeRecorder.setOutputFile(file.absolutePath)
                activeRecorder.prepare()
                activeRecorder.start()
                recorder = activeRecorder
                voiceFile = file
                recording = true
            } catch (e: Exception) {
                recorder?.release()
                recorder = null
                recording = false
                Toast.makeText(context, "Не удалось начать запись: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } else Toast.makeText(context, "Разреши доступ к микрофону для голосовых сообщений.", Toast.LENGTH_LONG).show()
    }
    fun toggleVoiceRecording() {
        if (!recording) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            val file = voiceFile
            try { recorder?.stop() } catch (_: Exception) { }
            recorder?.release()
            recorder = null
            recording = false
            voiceFile = null
            if (file != null && file.exists() && file.length() > 1200L) onSendVoice(Uri.fromFile(file))
            else Toast.makeText(context, "Запись слишком короткая.", Toast.LENGTH_SHORT).show()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try { recorder?.stop() } catch (_: Exception) { }
            recorder?.release()
            recorder = null
        }
    }
    LaunchedEffect(chat.messages.size) { if (chat.messages.isNotEmpty()) listState.animateScrollToItem(chat.messages.lastIndex) }
    Column(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF28282D), Color(0xFF111114), Color(0xFF060607)), radius = 1150f)).imePadding()
        .pointerInput(chat.id) {
            var drag = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, amount -> drag += amount },
                onDragEnd = { if (drag > 95f) onBack(); drag = 0f },
                onDragCancel = { drag = 0f }
            )
        }) {
        Row(Modifier.fillMaxWidth()
            .background(Color(0xAA242428))
            .border(width = 0.7.dp, color = Color.White.copy(alpha = 0.13f))
            .padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", Modifier.clickable { onBack() }.padding(horizontal = 9.dp), fontSize = 31.sp, color = Ink)
            val chatAvatar = remember(chat.avatar) { decodeAvatar(chat.avatar) }
            Box(Modifier.size(42.dp).clip(CircleShape).clickable { onTitleTap() }, Alignment.Center) {
                if (chatAvatar != null) Image(chatAvatar, contentDescription = "Аватар собеседника", modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else Box(Modifier.fillMaxSize().background(PaleAccent), Alignment.Center) { Text(chat.title.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold) }
                if (peerOnline) Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Color(0xFF25B66A)).border(1.5.dp, SurfaceWhite, CircleShape))
            }
            Column(Modifier.weight(1f).clickable { onTitleTap() }.padding(start = 10.dp)) { Text(chat.title, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp); Text(chat.subtitle.substringAfter("·", chat.kind).trim(), color = Muted, fontSize = 11.sp) }
            CallActionIcon { onCallTap() }
            SpriteOrText("more_options", "···", 22)
        }
        AnimatedVisibility(peerTyping, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            TypingIndicator()
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (chat.messages.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(top = 150.dp), Alignment.Center) { Text(localized("Начните общение"), color = Muted, fontSize = 14.sp) } }
            items(chat.messages, key = { it.id }) { message ->
                AnimatedVisibility(
                    visible = deletingMessageId != message.id,
                    enter = fadeIn(tween(190)) + slideInHorizontally(tween(190)) { if (message.mine) it / 4 else -it / 4 } + androidx.compose.animation.scaleIn(tween(170), initialScale = 0.96f),
                    exit = fadeOut(tween(150)) + androidx.compose.animation.scaleOut(tween(150), targetScale = 0.96f)
                ) {
                MessageBubble(message, highlighted = highlightedId == message.id, onTap = { onMessageTap(message) }, onDoubleTap = { onQuickReact(message) }, onSwipeReply = { onSwipeReply(message) }, onUsernameClick = onUsernameClick, onGroupInviteClick = onGroupInviteClick, onReplyTap = {
                    val index = chat.messages.indexOfFirst { it.id == message.replyToId }
                    if (index >= 0) scope.launch { listState.animateScrollToItem(index); highlightedId = message.replyToId; delay(900); highlightedId = null }
                })
                }
            }
        }
        Column(Modifier.fillMaxWidth()
            .background(Color(0xAA242428))
            .border(width = 0.7.dp, color = Color.White.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 8.dp)) {
            AnimatedVisibility(replyMessage != null) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).background(PaleAccent, RoundedCornerShape(10.dp)).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(localized("Ответ на сообщение"), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold); Text(replyMessage?.text ?: "Вложение", color = Ink, fontSize = 12.sp, maxLines = 1) }
                    Text("×", Modifier.clickable { onCancelReply() }, color = Accent, fontSize = 20.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(CircleShape).clickable { showAttach = true }, Alignment.Center) { SpriteOrText("attachment_paperclip", "+", 21) }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Color(0xAA3A3A40)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp)).padding(horizontal = 15.dp, vertical = 12.dp)) {
                    if (draft.isEmpty()) Text(localized("Сообщение"), color = Muted, fontSize = 14.sp)
                    BasicTextField(value = draft, onValueChange = onDraft, modifier = Modifier.fillMaxWidth(), textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 15.sp), cursorBrush = SolidColor(Accent), maxLines = 5, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { onSend() }))
                }
                Spacer(Modifier.width(5.dp))
                Box(Modifier.size(40.dp).clip(CircleShape).background(if (recording) Color(0xFFD94B58) else PaleAccent).clickable { toggleVoiceRecording() }, Alignment.Center) {
                    if (recording) Text("■", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    else MicrophoneGlyph()
                }
                Spacer(Modifier.width(5.dp))
                Box(Modifier.size(44.dp).clip(CircleShape).background(Accent).clickable { onSend() }, Alignment.Center) { SpriteOrText("send_message", "➤", 22, tint = Color.White) }
            }
        }
    }
    if (showAttach) AttachmentSheet(onDismiss = { showAttach = false }, onPhoto = { showAttach = false; onPickImage() }, onVideo = { showAttach = false; onPickVideo() }, onGif = { showAttach = false; onPickGif() }, onSticker = { showAttach = false; onOpenStickers() })
}

@Composable
private fun MessageBubble(message: KMMessage, highlighted: Boolean, onTap: () -> Unit, onDoubleTap: () -> Unit, onSwipeReply: () -> Unit, onUsernameClick: (String) -> Unit, onGroupInviteClick: (String) -> Unit, onReplyTap: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp, bottomStart = if (message.mine) 17.dp else 5.dp, bottomEnd = if (message.mine) 5.dp else 17.dp))
                .background(if (highlighted) Color(0xFFFFE8A3) else if (message.mine) Color(0xFFF5F5F6) else Color(0xB83C3C42))
                .border(0.7.dp, if (message.mine) Color.White else Color.White.copy(alpha = 0.16f), RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp, bottomStart = if (message.mine) 17.dp else 5.dp, bottomEnd = if (message.mine) 5.dp else 17.dp))
                .pointerInput(message.id) { detectTapGestures(onTap = { onTap() }, onDoubleTap = { onDoubleTap() }) }
                .pointerInput(message.id) {
                    var drag = 0f
                    detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> drag += amount }, onDragEnd = { if (drag < -55f) onSwipeReply(); drag = 0f }, onDragCancel = { drag = 0f })
                }
                .padding(horizontal = 13.dp, vertical = 9.dp)
        ) {
            if (message.forwardedFrom.isNotBlank()) Text("Переслано из ${message.forwardedFrom}", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            if (message.replyToId != null) {
                val preview = "Ответ на сообщение"
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(if (message.mine) Color.White.copy(alpha = 0.55f) else PaleAccent).clickable { onReplyTap() }.padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(30.dp).background(Accent, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(7.dp)); Text(message.replyPreview.ifBlank { preview }, color = Accent, fontSize = 11.sp, maxLines = 2)
                }
                Spacer(Modifier.height(5.dp))
            }
            when (message.mediaType) {
                "image", "gif" -> MediaImage(message.mediaUri, message.mediaType == "gif")
                "video" -> MediaVideo(message.mediaUri)
                "audio" -> AudioMessagePlayer(message.mediaUri)
                "sticker" -> Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) { Text(message.text, color = Accent, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            }
            if (message.giftKey.isNotBlank()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    GiftArtwork(message.giftKey, Modifier.size(68.dp))
                    Column(Modifier.padding(start = 10.dp)) {
                        Text("Коллекционный подарок", color = if (message.mine) Color(0xFF5D4A9A) else Color(0xFFD4C8FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text(message.text.removePrefix("Подарок: "), color = if (message.mine) Color(0xFF17171A) else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (message.caption.isNotBlank()) Text(message.caption, color = if (message.mine) Color(0xFF222226) else Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
            if (message.text.isNotBlank() && message.mediaType != "sticker") {
                val richText = buildAnnotatedString {
                    val regex = Regex("@([A-Za-z0-9_]{4,20})")
                    val groupRegex = Regex("https://kayromesseng\\.freesrv\\.com/join/([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)
                    val matches = (regex.findAll(message.text).map { Triple(it.range.first, it.range.last + 1, "username" to it.groupValues[1]) } +
                        groupRegex.findAll(message.text).map { Triple(it.range.first, it.range.last + 1, "group_invite" to it.groupValues[1]) }).sortedBy { it.first }
                    var cursor = 0
                    matches.forEach { (start, end, annotation) ->
                        if (start >= cursor) {
                            append(message.text.substring(cursor, start))
                            pushStringAnnotation(tag = annotation.first, annotation = annotation.second)
                            withStyle(SpanStyle(color = Accent, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold)) { append(message.text.substring(start, end)) }
                            pop()
                            cursor = end
                        }
                    }
                    append(message.text.substring(cursor))
                }
                if (message.animateText && message.mine && !message.text.contains("/join/")) {
                    AnimatedTypingText(message.text, richText, onUsernameClick)
                } else {
                    ClickableText(
                        text = richText,
                        style = androidx.compose.ui.text.TextStyle(color = if (message.mine) Color(0xFF17171A) else Color.White, fontSize = 15.sp, lineHeight = 20.sp),
                        onClick = { offset ->
                            richText.getStringAnnotations("username", offset, offset).firstOrNull()?.let { onUsernameClick(it.item) }
                            richText.getStringAnnotations("group_invite", offset, offset).firstOrNull()?.let { onGroupInviteClick(it.item) }
                        }
                    )
                }
            }
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { if (message.edited) Text("изм.", color = if (message.mine) Color(0xFF77777E) else Color.White.copy(alpha = 0.62f), fontSize = 9.sp); Text(message.time, color = if (message.mine) Color(0xFF77777E) else Color.White.copy(alpha = 0.62f), fontSize = 10.sp); if (message.mine) MessageDeliveryMark(message.read) }
        }
        if (message.reaction.isNotBlank()) Text(message.reaction, Modifier.padding(horizontal = 8.dp).offset(y = (-3).dp), fontSize = 14.sp)
    }
}

@Composable
private fun AnimatedTypingText(text: String, richText: AnnotatedString, onUsernameClick: (String) -> Unit) {
    var visibleCount by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        visibleCount = 0
        while (visibleCount < text.length) {
            visibleCount = (visibleCount + if (text.length > 120) 3 else 2).coerceAtMost(text.length)
            delay(if (text.length > 120) 12 else 22)
        }
    }
    val shown = remember(richText, visibleCount) {
        AnnotatedString(
            text = richText.text.take(visibleCount),
            spanStyles = richText.spanStyles.filter { it.start < visibleCount }.map { it.copy(end = it.end.coerceAtMost(visibleCount)) },
            paragraphStyles = richText.paragraphStyles
        )
    }
    ClickableText(
        text = shown,
        style = androidx.compose.ui.text.TextStyle(color = Color(0xFF17171A), fontSize = 15.sp, lineHeight = 20.sp),
        onClick = { offset -> shown.getStringAnnotations("username", offset, offset).firstOrNull()?.let { onUsernameClick(it.item) } }
    )
}


@Composable
private fun MicrophoneGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(Accent, topLeft = androidx.compose.ui.geometry.Offset(w * 0.36f, h * 0.10f), size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.52f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f))
        val arc = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.20f, h * 0.46f)
            cubicTo(w * 0.20f, h * 0.88f, w * 0.80f, h * 0.88f, w * 0.80f, h * 0.46f)
        }
        drawPath(arc, Accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawLine(Accent, androidx.compose.ui.geometry.Offset(w * 0.50f, h * 0.79f), androidx.compose.ui.geometry.Offset(w * 0.50f, h * 0.96f), 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(Accent, androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.96f), androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.96f), 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
private fun CallActionIcon(onClick: () -> Unit) {
    Canvas(Modifier.size(42.dp).clip(CircleShape).clickable { onClick() }) {
        drawCircle(if (darkPalette) Color(0xFF33436A) else Color(0xFFE8ECFF), radius = size.minDimension * 0.49f)
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.31f, size.height * 0.23f)
            cubicTo(size.width * 0.25f, size.height * 0.31f, size.width * 0.34f, size.height * 0.57f, size.width * 0.49f, size.height * 0.69f)
            cubicTo(size.width * 0.61f, size.height * 0.79f, size.width * 0.72f, size.height * 0.70f, size.width * 0.75f, size.height * 0.61f)
            moveTo(size.width * 0.31f, size.height * 0.23f)
            lineTo(size.width * 0.43f, size.height * 0.18f)
            lineTo(size.width * 0.55f, size.height * 0.37f)
            lineTo(size.width * 0.47f, size.height * 0.48f)
            moveTo(size.width * 0.57f, size.height * 0.57f)
            lineTo(size.width * 0.69f, size.height * 0.50f)
            lineTo(size.width * 0.81f, size.height * 0.62f)
        }
        drawPath(p, Accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun AudioMessagePlayer(uri: String) {
    val context = LocalContext.current
    var player by remember(uri) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(uri) { mutableStateOf(false) }
    var loading by remember(uri) { mutableStateOf(false) }
    DisposableEffect(uri) {
        onDispose {
            try { player?.release() } catch (_: Exception) { }
            player = null
        }
    }
    Row(
        Modifier.widthIn(min = 190.dp, max = 260.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (darkPalette) Color(0x332D3D68) else Color(0xFFE9EDFF))
            .clickable {
                if (playing) {
                    player?.pause()
                    playing = false
                } else if (player != null) {
                    player?.start()
                    playing = true
                } else {
                    try {
                        loading = true
                        val mp = MediaPlayer()
                        player = mp
                        mp.setDataSource(uri)
                        mp.setOnPreparedListener {
                            loading = false
                            it.start()
                            playing = true
                        }
                        mp.setOnCompletionListener {
                            playing = false
                            loading = false
                            it.seekTo(0)
                        }
                        mp.setOnErrorListener { _, _, _ ->
                            loading = false
                            playing = false
                            try { mp.release() } catch (_: Exception) { }
                            player = null
                            Toast.makeText(context, "Не удалось воспроизвести аудио", Toast.LENGTH_SHORT).show()
                            true
                        }
                        mp.prepareAsync()
                    } catch (e: Exception) {
                        loading = false
                        Toast.makeText(context, e.message ?: "Ошибка аудио", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (loading) "…" else if (playing) "Ⅱ" else "▶", color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Column {
            Text("Голосовое сообщение", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(if (loading) "Загрузка…" else if (playing) "Воспроизведение" else "Нажми для прослушивания", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun MediaImage(uri: String, animated: Boolean) {
    if (uri.startsWith("http://") || uri.startsWith("https://")) {
        var bitmap by remember(uri) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
        LaunchedEffect(uri) {
            bitmap = withContext(Dispatchers.IO) {
                try { URL(uri).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                catch (_: Exception) { null }
            }
        }
        if (bitmap != null) Image(bitmap!!, contentDescription = "Изображение", modifier = Modifier.widthIn(max = 248.dp).heightIn(max = 210.dp).clip(RoundedCornerShape(10.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        else Box(Modifier.fillMaxWidth().height(150.dp).background(Page, RoundedCornerShape(10.dp)), Alignment.Center) { Text("Загрузка фото…", color = Muted, fontSize = 11.sp) }
    } else {
        val parsed = remember(uri) { Uri.parse(uri) }
        AndroidView(factory = { ctx ->
            ImageView(ctx).apply {
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (animated && Build.VERSION.SDK_INT >= 28) {
                    try {
                        val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.contentResolver, parsed))
                        setImageDrawable(drawable)
                        if (drawable is AnimatedImageDrawable) drawable.start()
                    } catch (_: Exception) { setImageURI(parsed) }
                } else setImageURI(parsed)
            }
        }, update = { view -> if (view.drawable == null) view.setImageURI(parsed) }, modifier = Modifier.widthIn(max = 248.dp).heightIn(max = 210.dp).clip(RoundedCornerShape(10.dp)))
    }
    if (animated) Text("GIF", color = Muted, fontSize = 9.sp)
}

@Composable
private fun MediaVideo(uri: String) {
    val parsed = remember(uri) { Uri.parse(uri) }
    AndroidView(factory = { ctx -> VideoView(ctx).apply { setMediaController(MediaController(ctx)); setVideoURI(parsed); setOnPreparedListener { it.isLooping = false } } }, modifier = Modifier.widthIn(max = 248.dp).height(150.dp).clip(RoundedCornerShape(10.dp)))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachmentSheet(onDismiss: () -> Unit, onPhoto: () -> Unit, onVideo: () -> Unit, onGif: () -> Unit, onSticker: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceWhite) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 25.dp)) {
            Text("Вложения", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            ActionRow("photo_gallery", "Фото", "▧", onPhoto); ActionRow("video_camera", "Видео", "▶", onVideo); ActionRow("video_player", "GIF", "GIF", onGif); ActionRow("emoji_face", "Стикеры", "✦", onSticker)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StickerPickerSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val stickers = listOf("ПРИВЕТ!", "СПАСИБО", "ОК", "КЛАСС!", "УРА!", "НА СВЯЗИ", "ХОРОШО", "ПОЗДРАВЛЯЮ")
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceWhite) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("Стикеры", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            stickers.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { label -> Box(Modifier.weight(1f).padding(vertical = 5.dp).height(76.dp).clip(RoundedCornerShape(16.dp)).background(PaleAccent).clickable { onPick(label) }, Alignment.Center) { Text(label, color = Accent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) } } } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionsSheet(message: KMMessage, onDismiss: () -> Unit, onGiftSell: () -> Unit, onReact: (String) -> Unit, onReply: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onCopy: () -> Unit, onForward: () -> Unit, onInfo: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceWhite, shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFD5D8DE)) }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
            Text("Реакция", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { listOf("👍", "❤️", "🔥", "😂", "😮", "👏").forEach { reaction -> Box(Modifier.size(43.dp).clip(CircleShape).background(if (message.reaction == reaction) PaleAccent else Page).clickable { onReact(reaction) }, Alignment.Center) { Text(reaction, fontSize = 21.sp) } } }
            Spacer(Modifier.height(15.dp)); HorizontalDivider(color = Line); Spacer(Modifier.height(8.dp))
            ActionRow("reply_message", "Ответить", "↩", onReply)
            if (message.mine && message.text.isNotBlank()) ActionRow("edit_message", "Изменить", "✎", onEdit)
            ActionRow("copy", "Копировать", "▢", onCopy); ActionRow("forward_message", "Переслать", "➦", onForward); ActionRow("about_info", "Информация", "i", onInfo)
            if (message.giftKey.isNotBlank() && !message.mine && message.giftId > 0L) ActionRow("gift", "Продать подарок за Grims", "G", onGiftSell)
            if (message.mine) ActionRow("delete_message", "Удалить", "⌫", onDelete, danger = true)
        }
    }
}

@Composable
private fun ActionRow(icon: String, label: String, fallback: String, onClick: () -> Unit, danger: Boolean = false) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 11.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteOrText(icon, fallback, 21, tint = if (danger) Color(0xFFD64B55) else Ink); Spacer(Modifier.width(14.dp)); Text(label, color = if (danger) Color(0xFFD64B55) else Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForwardPickerSheet(chats: List<KMChat>, onDismiss: () -> Unit, onSelect: (KMChat) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceWhite) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Text("Переслать в…", Modifier.padding(horizontal = 20.dp, vertical = 10.dp), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (chats.isEmpty()) Text("Нет других чатов для пересылки", Modifier.padding(20.dp), color = Muted)
            LazyColumn(Modifier.heightIn(max = 420.dp)) { items(chats, key = { it.id }) { chat -> ChatRow(chat, onClick = { onSelect(chat) }) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateChatSheet(onDismiss: () -> Unit, onJoin: (String) -> Unit, onCreate: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var kind by remember { mutableStateOf("Личный чат") }
    var inviteCode by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceWhite) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Создать", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink); Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Личный чат", "Группа", "Канал").forEach { option -> FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option) }) } }
            Spacer(Modifier.height(12.dp)); OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (kind == "Личный чат") "Имя контакта" else "Название") }, singleLine = true, shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(16.dp)); Button(onClick = { if (title.isNotBlank()) onCreate(title.trim(), kind) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp), enabled = title.isNotBlank()) { Text("Создать $kind") }
            HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 14.dp))
            Text("Вступить в группу", color = Ink, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = inviteCode, onValueChange = { inviteCode = it.trim().take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text("Код приглашения или ссылка") }, singleLine = true)
            Button(onClick = { val code = Regex("/join/([A-Za-z0-9_-]+)").find(inviteCode)?.groupValues?.get(1) ?: inviteCode; onJoin(code) }, enabled = inviteCode.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Посмотреть и вступить") }
        }
    }
}

@Composable
private fun AddContactDialog(userId: String, onDismiss: () -> Unit, onAdd: (String, (Boolean, String) -> Unit) -> Unit) {
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("Добавить контакт") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Введи KayroMess ID, @username или внутренний номер из 9 цифр.", color = Muted, fontSize = 13.sp)
                OutlinedTextField(value = value, onValueChange = { value = it.filter { ch -> ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '@' || ch == '+' }.take(24); error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text("ID / @username / 9 цифр") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(enabled = !loading, onClick = {
            val normalized = value.trim()
            val isNumber = normalized.matches(Regex("\\d{9}")) || normalized.matches(Regex("\\+\\d{10,12}"))
            val isUsername = !isNumber && (normalized.startsWith("@") || normalized.matches(Regex("[A-Za-z0-9_]{4,20}")))
            when {
                !isNumber && !isUsername && !normalized.uppercase(Locale.ROOT).matches(Regex("KM-[A-Z0-9]{8}")) -> error = "Введи ID, @username или 9-значный номер"
                normalized.uppercase(Locale.ROOT) == userId -> error = "Это твой собственный ID"
                else -> {
                    loading = true
                    onAdd(normalized) { success, message ->
                        loading = false
                        if (success) onDismiss() else error = message
                    }
                }
            }
        }) { if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Открыть чат") } },
        dismissButton = { TextButton(enabled = !loading, onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ProfileEditDialog(name: String, username: String, bio: String, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var n by remember { mutableStateOf(name) }
    var u by remember { mutableStateOf(username) }
    var b by remember { mutableStateOf(bio) }
    val validUsername = u.matches(Regex("[A-Za-z0-9_]{4,20}"))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Личные данные") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(n, { n = it.take(40) }, label = { Text("Имя") }, singleLine = true)
                OutlinedTextField(u, { value -> u = value.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' }.take(20) }, label = { Text("Юзернейм (от 4 символов)") }, prefix = { Text("@") }, singleLine = true)
                if (!validUsername) Text("Только латиница, цифры и _. Минимум 4 символа.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                OutlinedTextField(b, { b = it }, label = { Text("О себе") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { if (n.isNotBlank() && validUsername) onSave(n.trim(), u.trim(), b.trim()) }, enabled = n.isNotBlank() && validUsername) { Text(localized("Сохранить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun NewsComposeDialog(error: String, onDismiss: () -> Unit, onPublish: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новость KayroMess") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Заголовок") }, singleLine = true)
                OutlinedTextField(body, { body = it.take(5000) }, modifier = Modifier.fillMaxWidth(), label = { Text("Текст новости") }, minLines = 4)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Text("Публикация будет доступна всем пользователям после подключения к серверу.", color = Muted, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank() && body.isNotBlank(), onClick = { onPublish(title.trim(), body.trim()) }) { Text("Опубликовать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun EditMessageDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Изменить сообщение") }, text = { OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), minLines = 2) }, confirmButton = { TextButton(onClick = { if (value.isNotBlank()) onSave(value.trim()) }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun SpriteOrText(name: String, fallback: String, size: Int, tint: Color = Ink) {
    val id = when (name) {
        "chat_bubble" -> R.drawable.km_ic_message_circle
        "add_contact" -> R.drawable.km_ic_user_plus
        "channel_broadcast" -> R.drawable.km_ic_broadcast
        "profile" -> R.drawable.km_ic_user
        "compose_new_chat" -> R.drawable.km_ic_message_plus
        "edit_profile" -> R.drawable.km_ic_user_edit
        "more_options" -> R.drawable.km_ic_dots
        "attachment_paperclip" -> R.drawable.km_ic_paperclip
        "send_message" -> R.drawable.km_ic_send
        "photo_gallery" -> R.drawable.km_ic_photo
        "video_camera" -> R.drawable.km_ic_video
        "video_player" -> R.drawable.km_ic_gif
        "emoji_face" -> R.drawable.km_ic_mood_smile
        "reply_message" -> R.drawable.km_ic_corner_up_left
        "edit_message" -> R.drawable.km_ic_edit
        "copy" -> R.drawable.km_ic_copy
        "forward_message" -> R.drawable.km_ic_share_3
        "about_info" -> R.drawable.km_ic_info_circle
        "delete_message" -> R.drawable.km_ic_trash
        "notification_bell_filled" -> R.drawable.km_ic_bell
        "privacy_shield" -> R.drawable.km_ic_shield_lock
        "appearance_theme" -> R.drawable.km_ic_palette
        "language_globe" -> R.drawable.km_ic_world
        "gift" -> R.drawable.km_ic_gift
        "account_security" -> R.drawable.km_ic_shield_check
        else -> 0
    }
    if (id != 0) {
        Image(
            painter = androidx.compose.ui.res.painterResource(id),
            contentDescription = null,
            modifier = Modifier.size(size.dp),
            colorFilter = ColorFilter.tint(tint)
        )
    } else {
        Text(fallback, color = tint, fontSize = (size * 0.82f).sp, fontWeight = FontWeight.Medium)
    }
}

private fun decodeAvatar(value: String): androidx.compose.ui.graphics.ImageBitmap? {
    if (value.isBlank() || !value.contains("base64,")) return null
    return try {
        val bytes = Base64.decode(value.substringAfter("base64,"), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) { null }
}

private fun saveChats(prefs: android.content.SharedPreferences, chats: List<KMChat>) {
    val array = JSONArray()
    chats.forEach { chat ->
        val obj = JSONObject().put("id", chat.id).put("title", chat.title).put("kind", chat.kind).put("subtitle", chat.subtitle).put("avatar", chat.avatar)
        val messages = JSONArray()
        chat.messages.forEach { m -> messages.put(JSONObject().put("id", m.id).put("text", m.text).put("mine", m.mine).put("time", m.time).put("reaction", m.reaction).put("reply", m.reply).put("edited", m.edited).put("replyToId", m.replyToId ?: JSONObject.NULL).put("forwardedFrom", m.forwardedFrom).put("mediaUri", m.mediaUri).put("mediaType", m.mediaType).put("caption", m.caption).put("replyPreview", m.replyPreview).put("read", m.read)) }
        obj.put("messages", messages); array.put(obj)
    }
    prefs.edit().putString("chats", array.toString()).apply()
}

private fun loadChats(prefs: android.content.SharedPreferences): List<KMChat> {
    val raw = prefs.getString("chats", null)
    if (raw.isNullOrBlank()) return listOf(KMChat(1, "Служба KayroMess", "Канал", "Официальные новости и помощь"))
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i); val messagesJson = o.optJSONArray("messages") ?: JSONArray()
            val messages = (0 until messagesJson.length()).map { j ->
                val m = messagesJson.getJSONObject(j); val replyId = if (m.isNull("replyToId")) null else m.optLong("replyToId")
                KMMessage(m.optLong("id"), m.optString("text"), m.optBoolean("mine"), m.optString("time"), m.optString("reaction"), m.optString("reply"), m.optBoolean("edited"), replyId, m.optString("forwardedFrom"), m.optString("mediaUri"), m.optString("mediaType"), m.optString("replyPreview"), m.optBoolean("read"), m.optString("caption"))
            }
            KMChat(o.optLong("id"), o.optString("title"), o.optString("kind"), o.optString("subtitle"), messages, o.optString("avatar"))
        }
    } catch (_: Exception) { listOf(KMChat(1, "Служба KayroMess", "Канал", "Официальные новости и помощь")) }
}
