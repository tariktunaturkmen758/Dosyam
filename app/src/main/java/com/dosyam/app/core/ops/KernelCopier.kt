package com.dosyam.app.core.ops

import android.os.CancellationSignal
import android.os.FileUtils
import android.os.OperationCanceledException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * android.os.FileUtils.copy: çekirdeğin sendfile/splice yolunu kullanır (API 29+),
 * baytlar kullanıcı alanına hiç taşınmaz.
 */
class KernelCopier : ByteCopier {
    override fun copy(src: File, dst: File, onBytes: (Long) -> Unit, cancelled: () -> Boolean, sync: Boolean) {
        if (cancelled()) throw OperationCancelledException()
        val signal = CancellationSignal()
        FileInputStream(src).use { input ->
            FileOutputStream(dst).use { output ->
                val total = try {
                    FileUtils.copy(input.fd, output.fd, signal, Runnable::run) { progress ->
                        if (cancelled()) signal.cancel() else onBytes(progress)
                    }
                } catch (e: OperationCanceledException) {
                    throw OperationCancelledException()
                }
                if (sync) output.fd.sync()
                onBytes(total)
            }
        }
    }
}
