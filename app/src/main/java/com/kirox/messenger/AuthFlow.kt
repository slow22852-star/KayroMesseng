package com.kirox.messenger

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    suspend fun updateProfile(token: String, name: String, surname: String, username: String, avatar: String, nicknamePhoto: String = "") =
        post("/api/profile/update", JSONObject().put("name", name).put("surname", surname).put("username", username).put("avatar", avatar).put("nickname_photo", nicknamePhoto), token)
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
    var stage by remember { mutableStateOf("email") }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var verificationToken by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("avatar_0") }
    var error by remember { mutableStateOf("") }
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

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0D1420), AuthBase, Color(0xFF17233A))))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp).padding(top = 34.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(Color(0xFF8493FF), Color(0xFF4F60C8)))), Alignment.Center) {
                Text("K", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(15.dp))
            Text("KayroMess", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Общение начинается здесь", color = Color(0xFF9CAAC0), fontSize = 13.sp)
            Spacer(Modifier.height(34.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                listOf("email", "code", "profile", "avatar").forEachIndexed { index, key ->
                    val active = listOf("email", "code", "profile", "avatar").indexOf(stage) >= index
                    Box(Modifier.weight(1f).height(3.dp).padding(horizontal = 3.dp).clip(CircleShape).background(if (active) AuthAccent else Color(0xFF354155)))
                }
            }
            Spacer(Modifier.height(24.dp))
            AnimatedContent(targetState = stage, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) }, label = "auth-stage") { current ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(AuthPanel).border(1.dp, Color(0xFF334158), RoundedCornerShape(26.dp)).padding(22.dp)) {
                    when (current) {
                        "email" -> {
                            Text("Добро пожаловать", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Введите почту. Мы отправим на неё одноразовый код для входа.", color = Color(0xFFAAB5C6), fontSize = 14.sp)
                            Spacer(Modifier.height(22.dp))
                            AuthField(email, { email = it; error = "" }, "Электронная почта", KeyboardType.Email)
                            Spacer(Modifier.height(16.dp))
                            AuthButton("Получить код", busy, email.contains("@") && email.contains(".")) {
                                runRequest { KayroApi.requestCode(email.trim()); stage = "code" }
                            }
                        }
                        "code" -> {
                            Text("Проверьте почту", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Код из 6 цифр отправлен на $email", color = Color(0xFFAAB5C6), fontSize = 14.sp)
                            Spacer(Modifier.height(22.dp))
                            AuthField(code, { code = it.filter(Char::isDigit).take(6); error = "" }, "Код подтверждения", KeyboardType.Number)
                            Spacer(Modifier.height(16.dp))
                            AuthButton("Подтвердить", busy, code.length == 6) {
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
                            TextButton(onClick = { stage = "email"; code = ""; error = "" }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Изменить почту", color = AuthAccent) }
                        }
                        "profile" -> {
                            Text("Создаём профиль", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Имя обязательно. Фамилию можно не указывать.", color = Color(0xFFAAB5C6), fontSize = 14.sp)
                            Spacer(Modifier.height(18.dp))
                            AuthField(name, { name = it.take(40); error = "" }, "Имя")
                            Spacer(Modifier.height(10.dp))
                            AuthField(surname, { surname = it.take(50) }, "Фамилия (необязательно)")
                            Spacer(Modifier.height(10.dp))
                            AuthField(username, { username = it.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' }.take(20); suggestions = emptyList(); error = "" }, "Username — от 4 символов", KeyboardType.Ascii)
                            Text("Только латинские буквы, цифры и _", color = Color(0xFF8998AD), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                            if (suggestions.isNotEmpty()) {
                                Text("Свободные варианты:", color = Color(0xFFAAB5C6), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    suggestions.take(3).forEach { option ->
                                        Surface(color = Color(0xFF303E57), shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { username = option; suggestions = emptyList(); error = "" }) {
                                            Text("@$option", color = Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp), fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            AuthButton("Далее", busy, name.isNotBlank() && username.length >= 4) { stage = "avatar"; error = "" }
                        }
                        else -> {
                            Text("Выберите аватар", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Его можно будет изменить в профиле.", color = Color(0xFFAAB5C6), fontSize = 14.sp)
                            Spacer(Modifier.height(22.dp))
                            avatarColors.forEachIndexed { index, color ->
                                if (index % 3 == 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    for (j in index until minOf(index + 3, avatarColors.size)) {
                                        val selected = avatar == "avatar_$j"
                                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Color(avatarColors[j])).border(if (selected) 3.dp else 0.dp, Color.White, RoundedCornerShape(18.dp)).clickable { avatar = "avatar_$j" }, Alignment.Center) {
                                            Text(name.take(1).uppercase().ifBlank { "K" }, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            AuthButton("Завершить регистрацию", busy, true) {
                                runRequest {
                                    val result = KayroApi.register(verificationToken, name.trim(), surname.trim(), username.trim(), avatar)
                                    val user = result.optJSONObject("user") ?: JSONObject()
                                    onAuthenticated(result.optString("token"), user.optString("id"), user.optString("name"), user.optString("username"), user.optString("avatar"), user.optBoolean("is_admin"))
                                }
                            }
                            TextButton(onClick = { stage = "profile" }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Назад", color = AuthAccent) }
                        }
                    }
                }
            }
            if (busy) {
                Spacer(Modifier.height(20.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = AuthAccent, trackColor = Color(0xFF344157))
                Text("Защищённое соединение…", color = Color(0xFF9CAAC0), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(error, color = Color(0xFFFF9A9A), fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("KayroMess • защищённый вход по почте", color = Color(0xFF78879D), fontSize = 11.sp)
        }
    }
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
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = enabled && !busy, shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = AuthAccent, disabledContainerColor = Color(0xFF45516B))) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(text, fontWeight = FontWeight.SemiBold)
    }
}
