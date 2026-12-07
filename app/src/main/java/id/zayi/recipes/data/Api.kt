package id.zayi.recipes.data

import id.zayi.recipes.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Plain words for every failure. No codes, no host names. */
class ApiException(message: String, val signedOut: Boolean = false) :
    Exception(message)

const val MSG_NO_CONNECTION =
    "No connection. Check your connection and try again."
const val MSG_TIMEOUT = "The answer took too long. Try again in a moment."
const val MSG_SERVER = "The recipes server did not answer well. Try again later."
const val MSG_SIGNED_OUT = "Your sign-in has ended. Sign in again."
const val MSG_BAD_LOGIN = "That ID or password is not right. Try again."
const val MSG_TOO_MANY = "Too many tries. Wait a while, then try again."

fun plainNetworkError(e: Throwable): String = when (e) {
    is UnknownHostException -> MSG_NO_CONNECTION
    is SocketTimeoutException -> MSG_TIMEOUT
    else -> MSG_NO_CONNECTION
}

/**
 * Talks to the recipes bridge app API. The bridge holds the
 * Mealie token. This app holds only its device token.
 */
class Api(private val secrets: SecretStore) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val base: String get() = secrets.serverUrl.trimEnd('/')

    fun imageUrl(slug: String): String =
        "$base/api/app/img/${URLEncoder.encode(slug, "UTF-8")}"

    /** Header for image requests. */
    fun authHeader(): Pair<String, String> =
        "Authorization" to "Bearer ${secrets.token}"

    private fun request(path: String): Request.Builder =
        Request.Builder()
            .url(base + path)
            .header("User-Agent", "ZayiRecipes/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .apply {
                if (secrets.token.isNotBlank()) {
                    header("Authorization", "Bearer ${secrets.token}")
                }
            }

    private suspend inline fun <reified T> get(path: String): T =
        withContext(Dispatchers.IO) {
            try {
                http.newCall(request(path).build()).execute().use { resp ->
                    when {
                        resp.code == 401 ->
                            throw ApiException(MSG_SIGNED_OUT, signedOut = true)
                        !resp.isSuccessful -> throw ApiException(MSG_SERVER)
                        else -> json.decodeFromString<T>(
                            resp.body?.string().orEmpty())
                    }
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException(plainNetworkError(e))
            } catch (e: Exception) {
                throw ApiException(MSG_SERVER)
            }
        }

    private suspend inline fun <reified T> send(
        method: String,
        path: String,
        bodyJson: String,
    ): T = withContext(Dispatchers.IO) {
        try {
            val body = bodyJson.toRequestBody(
                "application/json".toMediaType())
            val builder = request(path)
            when (method) {
                "POST" -> builder.post(body)
                "DELETE" -> builder.delete(body)
                else -> builder.method(method, body)
            }
            http.newCall(builder.build()).execute().use { resp ->
                when {
                    resp.code == 401 ->
                        throw ApiException(MSG_SIGNED_OUT, signedOut = true)
                    !resp.isSuccessful -> throw ApiException(MSG_SERVER)
                    else -> {
                        val text = resp.body?.string().orEmpty()
                        if (text.isBlank()) json.decodeFromString<T>("{}")
                        else json.decodeFromString<T>(text)
                    }
                }
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(plainNetworkError(e))
        }
    }

    suspend fun login(
        serverUrl: String,
        username: String,
        password: String,
        deviceName: String,
    ): LoginResponse = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("username", username)
            put("password", password)
            put("device_name", deviceName)
        }.toString()
        val req = Request.Builder()
            .url(serverUrl.trimEnd('/') + "/api/app/login")
            .header("User-Agent", "ZayiRecipes/${BuildConfig.VERSION_NAME}")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> json.decodeFromString<LoginResponse>(
                        resp.body?.string().orEmpty())
                    401 -> throw ApiException(MSG_BAD_LOGIN)
                    429 -> throw ApiException(MSG_TOO_MANY)
                    else -> throw ApiException(MSG_SERVER)
                }
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(plainNetworkError(e))
        }
    }

    suspend fun me(): MeResponse = get("/api/app/me")

    suspend fun logout() {
        runCatching { send<MeResponse>("POST", "/api/app/logout", "{}") }
    }

    suspend fun home(): HomeResponse = get("/api/app/home")

    suspend fun filters(): FiltersResponse = get("/api/app/filters")

    suspend fun recipes(
        query: String = "",
        tag: String = "",
        category: String = "",
        tool: String = "",
        ingredient: String = "",
        fridge: List<String> = emptyList(),
        maxMinutes: Int? = null,
        favouritesOnly: Boolean = false,
        sort: String = "match",
        page: Int = 1,
        perPage: Int = 60,
    ): RecipesPage {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val params = mutableListOf(
            "page=$page", "per_page=$perPage", "sort=${enc(sort)}")
        if (query.isNotBlank()) params += "q=${enc(query)}"
        if (tag.isNotBlank()) params += "tag=${enc(tag)}"
        if (category.isNotBlank()) params += "category=${enc(category)}"
        if (tool.isNotBlank()) params += "tool=${enc(tool)}"
        if (ingredient.isNotBlank()) {
            params += "ingredient=${enc(ingredient)}"
        }
        if (fridge.isNotEmpty()) {
            params += "fridge=${enc(fridge.joinToString(","))}"
        }
        if (maxMinutes != null) params += "max_minutes=$maxMinutes"
        if (favouritesOnly) params += "favourites=1"
        return get("/api/app/recipes?" + params.joinToString("&"))
    }

    suspend fun detail(slug: String): RecipeDetail =
        get("/api/app/recipes/${URLEncoder.encode(slug, "UTF-8")}")

    suspend fun setFavourite(slug: String, favourite: Boolean) {
        val payload = buildJsonObject { put("favourite", favourite) }
            .toString()
        send<MeResponse>(
            "POST",
            "/api/app/recipes/${URLEncoder.encode(slug, "UTF-8")}/favourite",
            payload)
    }

    suspend fun markCooked(slug: String, note: String = "") {
        val payload = buildJsonObject { put("note", note) }.toString()
        send<MeResponse>(
            "POST",
            "/api/app/recipes/${URLEncoder.encode(slug, "UTF-8")}/cooked",
            payload)
    }

    suspend fun shopping(): ShoppingResponse = get("/api/app/shopping")

    suspend fun addRecipeToShopping(
        slug: String,
        scale: Double,
    ): ShoppingResponse {
        val payload = buildJsonObject {
            put("slug", slug)
            put("scale", scale)
        }.toString()
        return send("POST", "/api/app/shopping/add-recipe", payload)
    }

    suspend fun addShoppingItem(note: String): ShoppingResponse {
        val payload = buildJsonObject { put("note", note) }.toString()
        return send("POST", "/api/app/shopping/item", payload)
    }

    suspend fun setShoppingChecked(
        itemId: String,
        checked: Boolean,
    ): ShoppingResponse {
        val payload = buildJsonObject { put("checked", checked) }
            .toString()
        return send(
            "POST", "/api/app/shopping/item/$itemId/checked", payload)
    }

    suspend fun deleteShoppingItem(itemId: String): ShoppingResponse =
        send("DELETE", "/api/app/shopping/item/$itemId", "{}")

    suspend fun clearChecked(): ShoppingResponse =
        send("POST", "/api/app/shopping/clear-checked", "{}")

    suspend fun plan(startIso: String): PlanResponse =
        get("/api/app/plan?start=$startIso")

    suspend fun planAdd(
        dateIso: String,
        entryType: String,
        slug: String,
    ): PlanEntry {
        val payload = buildJsonObject {
            put("date", dateIso)
            put("entry_type", entryType)
            put("slug", slug)
        }.toString()
        return send("POST", "/api/app/plan", payload)
    }

    suspend fun planDelete(id: Int) {
        send<MeResponse>("DELETE", "/api/app/plan/$id", "{}")
    }

    suspend fun planShuffle(dateIso: String, entryType: String): PlanEntry {
        val payload = buildJsonObject {
            put("date", dateIso)
            put("entry_type", entryType)
        }.toString()
        return send("POST", "/api/app/plan/shuffle", payload)
    }

    suspend fun planShopping(startIso: String): ShoppingResponse {
        val payload = buildJsonObject { put("start", startIso) }.toString()
        return send("POST", "/api/app/plan/shopping", payload)
    }

    suspend fun planCopyLastWeek(startIso: String): PlanResponse {
        val payload = buildJsonObject { put("start", startIso) }.toString()
        return send("POST", "/api/app/plan/copy-last-week", payload)
    }

    suspend fun importUrl(url: String): ImportResponse {
        val payload = buildJsonObject { put("url", url) }.toString()
        return send("POST", "/api/app/import", payload)
    }
}
