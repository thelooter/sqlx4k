package io.github.smyrgeorge.sqlx4k.mysql

import io.github.smyrgeorge.sqlx4k.SQLError

// sqlx retries a refused connection until the acquire timeout.
internal actual val refusedConnectionCode: SQLError.Code = SQLError.Code.PoolTimedOut
