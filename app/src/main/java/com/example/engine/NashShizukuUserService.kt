package com.example.engine

import androidx.annotation.Keep
import com.example.shizuku.INashShizukuService
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

@Keep
class NashShizukuUserService : INashShizukuService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun executeCommand(command: String?): String {
        if (command.isNullOrBlank()) return ""
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val exit = process.waitFor()
            if (exit == 0) {
                stdout.ifBlank { "OK" }
            } else {
                "ERR($exit): ${stderr.ifBlank { stdout }}"
            }
        } catch (t: Throwable) {
            "EXC: ${t.message}"
        }
    }
}
