package com.example.spendly

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.*

// The JSON shape on the server. Check names and paths against the Postman collection.
@Serializable
data class ExpenseDto(
    val id: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val createdDate: String,
    val remark: String? = null
)

private val apiDate = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

fun Expense.toDto() = ExpenseDto(
    id, amount, currency,
    category.replaceFirstChar { it.uppercase() },   // server: "Food", app: "food"
    OffsetDateTime.of(date.atStartOfDay(), ZoneOffset.UTC).format(apiDate),
    remark
)

fun ExpenseDto.toExpense() = Expense(
    id, amount, currency,
    category.lowercase(),
    OffsetDateTime.parse(createdDate).toLocalDate(),
    remark?.ifBlank { null }
)

interface ExpenseApi {
    @GET("expenses")
    suspend fun getAll(): List<ExpenseDto>

    @POST("expenses")
    suspend fun create(@Body body: ExpenseDto): Response<Unit>

    @PUT("expenses/{id}")
    suspend fun update(@Path("id") id: String, @Body body: ExpenseDto): Response<Unit>

    @DELETE("expenses/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>
}

fun createExpenseApi(): ExpenseApi {
    // The only place the database header is written.
    val header = Interceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("X-DB-NAME", DB_NAME).build())
    }
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(OkHttpClient.Builder().addInterceptor(header).build())
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ExpenseApi::class.java)
}
