package com.kelin.app.data.bootstrap

import com.kelin.app.domain.model.BootstrapSnapshot

fun interface BootstrapService {
    suspend fun fetchBootstrap(): BootstrapSnapshot
}
