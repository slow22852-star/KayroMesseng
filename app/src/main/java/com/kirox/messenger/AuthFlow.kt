package com.kirox.messenger

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.DataOutputStream

private val AuthBase = Color(0xFF101725)
private val AuthPanel = Color(0xFF1A2536)
private val AuthAccent = Color(0xFF7888F2)
private val avatarColors = listOf(0xFF6878E8, 0xFF329DAB, 0xFF9B70D5, 0xFFDA8A55, 0xFF4E9B78, 0xFF637B9F)

internal object KayroApi {
    private val base: String get() = BuildConfig.API_BASE_URL.trimEnd('/').ifBlank { "https://YOUR-SERVER-DOMAIN" }

    private suspend fun post(path: String, body: JSONObject, token: String = ""): JSONObject = withContext(Dispatchers.IO) {
        if (base.contains("YOUR-SERVER-DOMAIN")) throw IllegalStateException("Сначала подключите адрес сервера KayroMess.")
        val connection = URL(base + path).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (token.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (response.isBlank()) JSONObject() else try { JSONObject(response) } catch (_: Exception) { JSONObject().put("detail", response.take(500)) }
            if (connection.responseCode !in 200..299) {
                val detail = json.opt("detail")
                if (detail is JSONObject) {
                    val options = detail.optJSONArray("suggestions")
                    val list = mutableListOf<String>()
                    if (options != null) for (i in 0 until options.length()) list += options.optString(i)
                    throw AuthApiException(detail.optString("message", "Ошибка"), list)
                }
                throw IllegalStateException(detail?.toString() ?: ("Ошибка сервера (" + connection.responseCode + ")"))
            }
            json
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun get(path: String, token: String): JSONObject = withContext(Dispatchers.IO) {
        if (base.contains("YOUR-SERVER-DOMAIN") || base.isBlank()) throw IllegalStateException("Сначала подключите адрес сервера KayroMess.")
        val connection = URL(base + path).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.setRequestProperty("Authorization", "Bearer $token")
        try {
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (response.isBlank()) JSONObject() else try { JSONObject(response) } catch (_: Exception) { JSONObject().put("detail", response.take(500)) }
            if (connection.responseCode !in 200..299) throw IllegalStateException(json.opt("detail")?.toString() ?: "Ошибка сервера")
            json
        } finally { connection.disconnect() }
    }

    suspend fun uploadMedia(token: String, fileName: String, mimeType: String, bytes: ByteArray): JSONObject = withContext(Dispatchers.IO) {
        val boundary = "----KayroMessBoundary" + System.currentTimeMillis()
        val connection = URL(base + "/api/media/upload").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 20000
        connection.readTimeout = 45000
        connection.doOutput = true
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        try {
            DataOutputStream(connection.outputStream).use { out ->
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(bytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (response.isBlank()) JSONObject() else try { JSONObject(response) } catch (_: Exception) { JSONObject().put("detail", response.take(500)) }
            if (connection.responseCode !in 200..299) throw IllegalStateException(json.opt("detail")?.toString() ?: "Не удалось загрузить файл")
            json
        } finally { connection.disconnect() }
    }

    fun absoluteMediaUrl(path: String): String = if (path.startsWith("http")) path else base + path

    suspend fun typing(token: String, peerId: String) =
        post("/api/typing/$peerId", JSONObject().put("typing", true), token)
    suspend fun isPeerTyping(token: String, peerId: String) = get("/api/typing/$peerId", token).optBoolean("typing")
    suspend fun grantSubscription(token: String, userId: String, days: Int) =
        post("/api/admin/subscription/$userId", JSONObject().put("days", days), token)
    suspend fun economy(token: String) = get("/api/economy", token)
    suspend fun createGroup(token: String, title: String) = post("/api/groups", JSONObject().put("title", title), token)
    suspend fun groups(token: String) = get("/api/groups", token)
    suspend fun previewGroupInvite(token: String, code: String) = get("/api/groups/invite/$code", token)
    suspend fun joinGroup(token: String, code: String) = post("/api/groups/join", JSONObject().put("invite_code", code), token)
    suspend fun myGifts(token: String) = get("/api/gifts/mine", token)
    suspend fun giftsForUser(token: String, userId: String) = get("/api/users/$userId/gifts", token)
    suspend fun sendGift(token: String, recipientId: String, giftKey: String) =
        post("/api/gifts/send", JSONObject().put("recipient_id", recipientId).put("gift_key", giftKey), token)
    suspend fun hideGift(token: String, giftId: Long, hidden: Boolean) =
        post("/api/gifts/$giftId/hide", JSONObject().put("hidden", hidden), token)
    suspend fun sellGift(token: String, giftId: Long) =
        post("/api/gifts/$giftId/sell", JSONObject(), token)
    suspend fun collectibleUsernames(token: String) = get("/api/usernames/collectible", token)
    suspend fun buyCollectibleUsername(token: String, username: String) =
        post("/api/usernames/collectible", JSONObject().put("username", username), token)
    suspend fun grantGrims(token: String, userId: String, amount: Int) =
        post("/api/admin/grims/$userId", JSONObject().put("amount", amount), token)
    suspend fun notifications(token: String) = get("/api/notifications", token)
    suspend fun markNotificationsRead(token: String, ids: JSONArray) =
        post("/api/notifications/read", JSONObject().put("ids", ids), token)
    suspend fun banUser(token: String, userId: String, reason: String) =
        post("/api/admin/users/$userId/ban", JSONObject().put("reason", reason).put("banned", true), token)
    suspend fun submitAppeal(token: String, message: String) =
        post("/api/appeals", JSONObject().put("message", message), token)
    suspend fun adminAppeals(token: String) = get("/api/admin/appeals", token)
    suspend fun resolveAppeal(token: String, appealId: Long, decision: String, reply: String = "") =
        post("/api/admin/appeals/$appealId/resolve", JSONObject().put("decision", decision).put("reply", reply), token)

    suspend fun sendMediaMessage(token: String, recipientId: String, mediaUrl: String, mediaType: String, replyToId: Long? = null, caption: String = "") =
        post("/api/messages/send", JSONObject().put("recipient_id", recipientId).put("text", if (mediaType == "audio") "Голосовое сообщение" else "").put("media_url", mediaUrl).put("media_type", mediaType).put("reply_to_id", replyToId ?: JSONObject.NULL).put("caption", caption), token)

    suspend fun chooseInternalNumber(token: String, number: String) =
        post("/api/profile/number", JSONObject().put("number", number), token)
    suspend fun profileMe(token: String) = get("/api/profile/me", token)
    suspend fun news(token: String) = get("/api/news", token)
    suspend fun ping(token: String) = post("/api/presence/ping", JSONObject(), token)
    suspend fun presence(token: String) = get("/api/presence", token)
    suspend fun lookupUser(token: String, id: String) = get("/api/users/by-id/$id", token)
    suspend fun lookupUserByNumber(token: String, number: String) = get("/api/users/by-number/" + java.net.URLEncoder.encode(number, "UTF-8"), token)
    suspend fun searchUsers(token: String, query: String) = get("/api/users/search?q=" + java.net.URLEncoder.encode(query, "UTF-8"), token)
    suspend fun inbox(token: String) = get("/api/chats", token)
    suspend fun markRead(token: String, peerId: String) = post("/api/messages/$peerId/read", JSONObject(), token)
    suspend fun setReaction(token: String, messageId: Long, reaction: String) = post("/api/messages/$messageId/reaction", JSONObject().put("reaction", reaction), token)
    suspend fun userPresence(token: String, userId: String) = get("/api/users/$userId/presence", token)
    suspend fun setBadges(token: String, userId: String, developer: Boolean, partner: Boolean) =
        post("/api/admin/badges/$userId", JSONObject().put("developer", developer).put("partner", partner), token)
    suspend fun sendMessage(token: String, recipientId: String, text: String, replyToId: Long? = null) =
        post("/api/messages/send", JSONObject().put("recipient_id", recipientId).put("text", text).put("reply_to_id", replyToId ?: JSONObject.NULL), token)
    suspend fun deleteMessage(token: String, messageId: Long) =
        post("/api/messages/$messageId/delete", JSONObject(), token)
    suspend fun messages(token: String, peerId: String) = get("/api/messages/$peerId", token)
    suspend fun messageReaders(token: String, messageId: Long) = get("/api/messages/$messageId/readers", token)
    suspend fun updateProfile(token: String, name: String, surname: String, username: String, avatar: String, nicknamePhoto: String = "", bannerUrl: String = "", bannerType: String = "") =
        post("/api/profile/update", JSONObject().put("name", name).put("surname", surname).put("username", username).put("avatar", avatar).put("nickname_photo", nicknamePhoto).put("banner_url", bannerUrl).put("banner_type", bannerType), token)
    suspend fun publishNews(token: String, title: String, body: String) =
        post("/api/admin/news", JSONObject().put("title", title).put("body", body), token)

    suspend fun requestCode(email: String) = post("/api/auth/request-code", JSONObject().put("email", email))
    suspend fun verifyCode(email: String, code: String) = post("/api/auth/verify-code", JSONObject().put("email", email).put("code", code))
    suspend fun register(verificationToken: String, name: String, surname: String, username: String, avatar: String) =
        post("/api/auth/register", JSONObject().put("verification_token", verificationToken).put("name", name).put("surname", surname).put("username", username).put("avatar", avatar))
}

private class AuthApiException(message: String, val suggestions: List<String>) : IllegalStateException(message)

@Composable
internal fun AuthFlowScreen(onAuthenticated: (String, String, String, String, String, Boolean) -> Unit) {
    var stage by rememberSaveable { mutableStateOf("intro") }
    var introPage by rememberSaveable { mutableIntStateOf(0) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var verificationToken by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var surname by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var avatar by rememberSaveable { mutableStateOf("avatar_0") }
    var error by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    val scope = rememberCoroutineScope()

    fun runRequest(block: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            error = ""
            try { block() }
            catch (e: Exception) {
                error = e.message ?: "Не удалось выполнить запрос"
                if (e is AuthApiException) suggestions = e.suggestions
            }
            finally { busy = false }
        }
    }

    val bg = Color(0xFF08090D)
    val panel = Color(0xFF191A20)
    val muted = Color(0xFF9B9DA7)
    val white = Color(0xFFF7F7FA)
    val accent = Color(0xFFBFC0C5)

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(Color(0xFF34343A), Color(0xFF17181D), bg),
                radius = 1150f
            )
        )
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp).imePadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("K A Y R O M E S S", color = Color(0xFFB9BAC0), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(26.dp))
            Box(
                Modifier.size(66.dp).clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF777982), Color(0xFF34353C))))
                    .border(1.dp, Color(0xFF777982), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("K", color = Color.White, fontSize = 37.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(12.dp))
            Text("KayroMess", color = white, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
            Text("Оставайся на связи", color = muted, fontSize = 13.sp)
            Spacer(Modifier.height(26.dp))

            AnimatedContent(
                targetState = stage,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "kayromess-auth"
            ) { current ->
                when (current) {
                    "intro" -> {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(3) { index ->
                                    Box(
                                        Modifier.weight(1f).height(3.dp).clip(CircleShape)
                                            .background(if (index <= introPage) Color.White else Color(0xFF45464D))
                                    )
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                                shape = RoundedCornerShape(30.dp),
                                color = Color(0xFF24252B).copy(alpha = 0.72f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.13f))
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 25.dp, vertical = 30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        Modifier.size(78.dp).clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(Color(0xFF777982), Color(0xFF28292F)))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (introPage) {
                                            0 -> Text("@", color = white, fontSize = 40.sp, fontWeight = FontWeight.Light)
                                            1 -> Text("K", color = white, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                                            else -> Text("✦", color = white, fontSize = 36.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(24.dp))
                                    Text(
                                        when (introPage) {
                                            0 -> "Твой @username"
                                            1 -> "Добро пожаловать\nв KayroMess"
                                            else -> "Общение без границ"
                                        },
                                        color = white, fontSize = 25.sp, lineHeight = 31.sp,
                                        fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        when (introPage) {
                                            0 -> "Придумай уникальное имя — по нему друзья смогут найти тебя и написать."
                                            1 -> "Мессенджер, в котором легко оставаться на связи с теми, кто тебе важен."
                                            else -> "Личные сообщения, фото, видео и голосовые — всё в одном месте."
                                        },
                                        color = muted, fontSize = 14.sp, lineHeight = 21.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            AuthButton(
                                when (introPage) { 0 -> "Создать аккаунт"; 1 -> "Далее"; else -> "Продолжить" },
                                false, true
                            ) {
                                if (introPage < 2) introPage++ else stage = "email"
                            }
                            TextButton(
                                onClick = { stage = "email"; error = "" },
                                modifier = Modifier.padding(top = 5.dp)
                            ) {
                                Text(
                                    if (introPage == 0) "У меня уже есть аккаунт" else "Пропустить",
                                    color = Color(0xFFD0D1D5), fontSize = 13.sp
                                )
                            }
                        }
                    }
                    "email" -> {
                        Column(Modifier.fillMaxWidth()) {
                            AuthBackButton { stage = "intro"; error = "" }
                            Spacer(Modifier.height(24.dp))
                            Text("Вход", color = white, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Введи электронную почту. Мы отправим одноразовый код для входа или регистрации.", color = muted, fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(26.dp))
                            GlassAuthField(email, { email = it; error = "" }, "Электронная почта", KeyboardType.Email)
                            Spacer(Modifier.height(22.dp))
                            AuthButton("Получить код", busy, email.contains("@") && email.contains(".")) {
                                runRequest { KayroApi.requestCode(email.trim()); stage = "code" }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Продолжая, ты соглашаешься с правилами KayroMess.", color = Color(0xFF777982), fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    "code" -> {
                        Column(Modifier.fillMaxWidth()) {
                            AuthBackButton { stage = "email"; code = ""; error = "" }
                            Spacer(Modifier.height(24.dp))
                            Text("Проверь почту", color = white, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Код из 6 цифр отправлен на $email", color = muted, fontSize = 14.sp)
                            Spacer(Modifier.height(24.dp))
                            GlassAuthField(code, { code = it.filter(Char::isDigit).take(6); error = "" }, "Код подтверждения", KeyboardType.Number)
                            Spacer(Modifier.height(18.dp))
                            AuthButton("Продолжить", busy, code.length == 6) {
                                runRequest {
                                    val result = KayroApi.verifyCode(email.trim(), code)
                                    if (result.optBoolean("needs_profile")) {
                                        verificationToken = result.optString("verification_token")
                                        stage = "profile"
                                    } else {
                                        val user = result.optJSONObject("user") ?: JSONObject()
                                        onAuthenticated(result.optString("token"), user.optString("id"), user.optString("name"), user.optString("username"), user.optString("avatar"), user.optBoolean("is_admin"))
                                    }
                                }
                            }
                            TextButton(onClick = { stage = "email"; code = ""; error = "" }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Изменить почту", color = Color(0xFFBFC0C5))
                            }
                        }
                    }
                    "profile" -> {
                        Column(Modifier.fillMaxWidth()) {
                            AuthBackButton { stage = "code"; error = "" }
                            Spacer(Modifier.height(24.dp))
                            Text("Создать профиль", color = white, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text("Так тебя будут видеть другие пользователи.", color = muted, fontSize = 14.sp, modifier = Modifier.padding(top = 7.dp, bottom = 22.dp))
                            GlassAuthField(name, { name = it.take(40); error = "" }, "Имя")
                            Spacer(Modifier.height(10.dp))
                            GlassAuthField(surname, { surname = it.take(50) }, "Фамилия (необязательно)")
                            Spacer(Modifier.height(10.dp))
                            GlassAuthField(username, { username = it.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' }.take(20); suggestions = emptyList(); error = "" }, "@username", KeyboardType.Ascii)
                            Text("Латинские буквы, цифры и _", color = Color(0xFF85868D), fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                            if (suggestions.isNotEmpty()) {
                                Text("Свободные варианты", color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    suggestions.take(3).forEach { option ->
                                        Surface(color = Color(0xFF33343A), shape = RoundedCornerShape(12.dp), modifier = Modifier.clickable { username = option; suggestions = emptyList(); error = "" }) {
                                            Text("@$option", color = white, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            AuthButton("Далее", busy, name.isNotBlank() && username.length >= 4) { stage = "avatar"; error = "" }
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxWidth()) {
                            AuthBackButton { stage = "profile" }
                            Spacer(Modifier.height(24.dp))
                            Text("Выбери аватар", color = white, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text("Его можно будет изменить позже.", color = muted, fontSize = 14.sp, modifier = Modifier.padding(top = 7.dp, bottom = 22.dp))
                            avatarColors.forEachIndexed { index, color ->
                                if (index % 3 == 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    for (j in index until minOf(index + 3, avatarColors.size)) {
                                        val selected = avatar == "avatar_$j"
                                        Box(
                                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(22.dp))
                                                .background(Color(avatarColors[j]))
                                                .border(if (selected) 2.dp else 0.dp, Color.White, RoundedCornerShape(22.dp))
                                                .clickable { avatar = "avatar_$j" },
                                            Alignment.Center
                                        ) {
                                            Text(name.take(1).uppercase().ifBlank { "K" }, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                            AuthButton("Завершить регистрацию", busy, true) {
                                runRequest {
                                    val result = KayroApi.register(verificationToken, name.trim(), surname.trim(), username.trim(), avatar)
                                    val user = result.optJSONObject("user") ?: JSONObject()
                                    onAuthenticated(result.optString("token"), user.optString("id"), user.optString("name"), user.optString("username"), user.optString("avatar"), user.optBoolean("is_admin"))
                                }
                            }
                        }
                    }
                }
            }

            if (busy) {
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color.White, trackColor = Color(0xFF45464D))
                Text("Подключаемся к KayroMess…", color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Surface(color = Color(0xFF482B30).copy(alpha = 0.75f), shape = RoundedCornerShape(14.dp)) {
                    Text(error, color = Color(0xFFFFB8BE), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Text("KAYROMESS  •  PRIVATE MESSAGING", color = Color(0xFF6D6F77), fontSize = 10.sp, letterSpacing = 1.2.sp)
        }
    }
}

@Composable
private fun AuthBackButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(42.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("‹", color = Color.White, fontSize = 30.sp, lineHeight = 30.sp)
        }
    }
}

@Composable
private fun GlassAuthField(value: String, onValueChange: (String) -> Unit, label: String, keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(20.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = Color(0xFFD9D9DE), unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
            focusedLabelColor = Color.White, unfocusedLabelColor = Color(0xFF9B9DA7),
            cursorColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.11f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.08f)
        )
    )
}
@Composable
private fun AuthField(value: String, onValueChange: (String) -> Unit, label: String, keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(15.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = AuthAccent, unfocusedBorderColor = Color(0xFF43516A),
            focusedLabelColor = AuthAccent, unfocusedLabelColor = Color(0xFF9CAAC0),
            cursorColor = AuthAccent,
            focusedContainerColor = Color(0xFF111B2A), unfocusedContainerColor = Color(0xFF111B2A)
        )
    )
}

@Composable
private fun AuthButton(text: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        enabled = enabled && !busy,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFF2F2F4),
            contentColor = Color(0xFF111115),
            disabledContainerColor = Color(0xFF55565D),
            disabledContentColor = Color(0xFFB7B8BE)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp, pressedElevation = 1.dp)
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color(0xFF111115), strokeWidth = 2.dp)
        else Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}
