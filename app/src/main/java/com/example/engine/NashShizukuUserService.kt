package com.example.engine

import androidx.annotation.Keep
import com.example.shizuku.INashShizukuService
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

@Keep
class NashShizukuUserService : INashShizukuService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun executeCommand(command: String?): String {
        if (command.isNullOrBlank()) return ""
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readText().trim()
            }
            val finished = process.waitFor(4, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "TIMEOUT"
            }
            val exit = process.exitValue()
            if (exit == 0) {
                output.ifBlank { "OK" }
            } else {
                "ERR($exit): ${output.ifBlank { "failed" }}"
            }
        } catch (t: Throwable) {
            "EXC: ${t.message}"
        }
    }
}
