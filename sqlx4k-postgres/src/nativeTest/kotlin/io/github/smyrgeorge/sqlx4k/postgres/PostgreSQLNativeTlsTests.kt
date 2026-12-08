@file:Suppress("SqlNoDataSourceInspection", "SqlDialectInspection")

package io.github.smyrgeorge.sqlx4k.postgres

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFailure
import assertk.assertions.isTrue
import io.github.smyrgeorge.sqlx4k.ConnectionPool
import io.github.smyrgeorge.sqlx4k.SQLError
import io.github.smyrgeorge.sqlx4k.impl.extensions.asBoolean
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

class PostgreSQLNativeTlsTests {

    private val tlsOnlyServer = "postgresql://localhost:15433/test"
    private val testCa = "../docker/postgres-tls/ca.crt"
    private val options = ConnectionPool.Options.builder().maxConnections(1).acquireTimeout(2.seconds).build()
    private val opened = mutableListOf<IPostgresSQL>()

    private fun connect(query: String): IPostgresSQL =
        testPostgreSQL(url = "$tlsOnlyServer?$query", options = options).also { opened += it }

    @AfterTest
    fun tearDown(): Unit = runBlocking { opened.forEach { it.close() } }

    private fun IPostgresSQL.isEncrypted(): Boolean = runBlocking {
        fetchAll("select ssl from pg_stat_ssl where pid = pg_backend_pid();").getOrThrow().first().get(0).asBoolean()
    }

    @Test
    fun `sslmode=require connects with TLS`() {
        assertThat(connect("sslmode=require").isEncrypted()).isTrue()
    }

    @Test
    fun `the default sslmode prefer connects with TLS`() {
        assertThat(connect("").isEncrypted()).isTrue()
    }

    @Test
    fun `sslmode=verify-full connects with the CA of the server`() {
        assertThat(connect("sslmode=verify-full&sslrootcert=$testCa").isEncrypted()).isTrue()
    }

    @Test
    fun `sslmode=verify-full rejects a certificate of an unknown CA`() {
        val res = runBlocking { runCatching { connect("sslmode=verify-full").fetchAll("select 1;").getOrThrow() } }
        assertThat(res).isFailure()
        assertThat((res.exceptionOrNull() as SQLError).message.orEmpty()).contains("UnknownIssuer")
    }

    @Test
    fun `a server accepting TLS only rejects a plain connection`() {
        val res = runBlocking { runCatching { connect("sslmode=disable").fetchAll("select 1;").getOrThrow() } }
        assertThat(res).isFailure()
        val error = res.exceptionOrNull() as SQLError
        assertThat(error.sqlState).isEqualTo("28000")
        assertThat(error.message.orEmpty()).contains("no encryption")
    }
}
