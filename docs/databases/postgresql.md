# PostgreSQL

```kotlin
implementation("io.github.smyrgeorge:sqlx4k-postgres:x.y.z")
```

On native targets the driver is backed by [sqlx](https://github.com/launchbadge/sqlx) (Rust), on the JVM by
[r2dbc-postgresql](https://github.com/pgjdbc/r2dbc-postgresql).

## Connecting

```kotlin
val db = PostgreSQL(
    url = "postgresql://localhost:15432/test",
    username = "postgres",
    password = "postgres",
    options = options // see Connection pool
)
```

In a multiplatform setup, use the `postgreSQL(...)` function instead, which takes the same parameters.

The URL scheme can be either `postgresql://` or `postgres://`, and each of the URL parts is optional:

```text
postgresql://
postgresql://localhost
postgresql://localhost:5433
postgresql://localhost/mydb
```

### TLS

On native targets the `sslmode` URL parameter controls TLS:

| `sslmode`          | Behavior                                                                   |
|--------------------|----------------------------------------------------------------------------|
| `disable`          | Never use TLS.                                                             |
| `prefer` (default) | Use TLS when the server supports it, without checking the certificate.     |
| `require`          | Fail if the server does not support TLS. Still no certificate check.       |
| `verify-ca`        | Like `require`, and check that a trusted CA signed the server certificate. |
| `verify-full`      | Like `verify-ca`, and check that the certificate matches the host name.    |

Unlike libpq, `require` never checks the certificate, even with `sslrootcert` set, and `allow` behaves like `disable`.

`verify-ca` and `verify-full` trust the Mozilla root certificates that ship inside the driver. The driver does not read
the system trust store. AWS RDS and other servers with a private CA need that CA's certificate as a PEM file in
`sslrootcert`:

```text
postgresql://mydb.xxxx.eu-central-1.rds.amazonaws.com/mydb?sslmode=verify-full&sslrootcert=/path/to/global-bundle.pem
```

`sslcert` and `sslkey` take a client certificate and its key. For any of these parameters missing from the URL, the
driver falls back to the libpq environment variables `PGSSLMODE`, `PGSSLROOTCERT`, `PGSSLCERT` and `PGSSLKEY`. On the
JVM, use the SSL options of [r2dbc-postgresql](https://github.com/pgjdbc/r2dbc-postgresql).

See [Connection pool](../guide/connection-pool.md) for the pool `options`.

## LISTEN / NOTIFY

```kotlin
// listen suspends while it listens: run it in a coroutine of its own, and cancel that to stop listening.
val listener = launch {
    db.listen("chan0") { notification: Postgres.Notification ->
        println(notification)
    }
}

(1..10).forEach {
    db.notify("chan0", "Hello $it")
    delay(1000)
}

listener.cancel() // Stops listening and closes the listener's connection.
```

`listen` also accepts a list of channels.

## Notes

- `executeWithResult` always reports a `null` `lastInsertId` on PostgreSQL: use `INSERT ... RETURNING id` with
  `fetchAll` instead (see [Running queries](../guide/queries.md#executewithresult)).
- Set the code generator's dialect to `postgresql` to enable the PostgreSQL array decoders (see
  [Code generation](../codegen/index.md#dialects)). The [Gradle plugin](../getting-started/gradle-plugin.md) does this
  for you.
- For message queues on top of PostgreSQL, see [PGMQ](../extensions/pgmq.md).
