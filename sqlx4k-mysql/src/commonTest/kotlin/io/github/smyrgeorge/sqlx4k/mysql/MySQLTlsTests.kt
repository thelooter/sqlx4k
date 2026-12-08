package io.github.smyrgeorge.sqlx4k.mysql

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFailure
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import io.github.smyrgeorge.sqlx4k.ConnectionPool
import io.github.smyrgeorge.sqlx4k.SQLError
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

// The MySQL server from `docker-compose.yml` serves TLS with a self-signed certificate it generated itself.
class MySQLTlsTests {

    private val options = ConnectionPool.Options.builder().maxConnections(1).acquireTimeout(2.seconds).build()
    private val opened = mutableListOf<IMySQL>()

    private fun connect(url: String): IMySQL = testMySQL(url = url, options = options).also { opened += it }

    @AfterTest
    fun tearDown(): Unit = runBlocking { opened.forEach { it.close() } }

    private fun IMySQL.cipher(): String =
        runBlocking { fetchAll("show session status like 'Ssl_cipher'").getOrThrow().first().get(1).asStringOrNull() }
            .orEmpty()

    @Test
    fun `ssl-mode is applied`() {
        assertThat(connect("mysql://localhost:13306/test").cipher()).isNotEmpty()
        assertThat(connect("mysql://localhost:13306/test?ssl-mode=required").cipher()).isNotEmpty()
        assertThat(connect("mysql://localhost:13306/test?sslmode=disabled").cipher()).isEqualTo("")
    }

    @Test
    fun `ssl-mode=verify_identity rejects a self-signed certificate`() {
        val res = runBlocking {
            runCatching { connect("mysql://localhost:13306/test?ssl-mode=verify_identity").fetchAll("select 1").getOrThrow() }
        }
        assertThat(res).isFailure()
        assertThat(res.exceptionOrNull()).isNotNull().isInstanceOf(SQLError::class)
    }
}
