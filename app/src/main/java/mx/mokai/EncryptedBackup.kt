package mx.mokai

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal class BackupPasswordException(message: String) : Exception(message)

private const val MAGIC_TEXT = "MOKAIENC"
private const val VERSION = 1
private const val ITERATIONS = 210_000
private const val SALT_BYTES = 16
private const val NONCE_BYTES = 12
private const val KEY_BITS = 256
private const val TAG_BITS = 128
private const val TAG_BYTES = TAG_BITS / 8
private const val CHUNK_BYTES = 64 * 1024
private const val HEADER_BYTES = 8 + 1 + 4 + SALT_BYTES + NONCE_BYTES
private val MAGIC = MAGIC_TEXT.toByteArray(Charsets.US_ASCII)
private val RANDOM = SecureRandom()

internal fun isEncryptedBackup(stream: InputStream): Boolean {
    stream.mark(MAGIC.size)
    val head = ByteArray(MAGIC.size)
    var count = 0
    while (count < head.size) {
        val read = stream.read(head, count, head.size - count)
        if (read < 0) break
        count += read
    }
    stream.reset()
    return count == MAGIC.size && head.contentEquals(MAGIC)
}

internal fun exportEncryptedArchive(book: Book, stream: OutputStream, password: CharArray) {
    val encrypted = EncryptingOutputStream(stream, password)
    try {
        exportArchive(book, encrypted)
        encrypted.finish()
    } catch (failure: Throwable) {
        encrypted.abort()
        throw failure
    }
}

internal fun openEncryptedArchive(stream: InputStream, password: CharArray): InputStream =
    DecryptingInputStream(stream, password)

private class Header(val salt: ByteArray, val nonce: ByteArray)
private class OpenedHeader(val header: ByteArray, val nonce: ByteArray, val key: ByteArray)

private fun openHeader(input: InputStream, password: CharArray): OpenedHeader {
    val raw = ByteArray(HEADER_BYTES)
    try {
        readFully(input, raw, 0, HEADER_BYTES)
        require(raw.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "No es una copia cifrada de Mokai." }
        val parsed = parseHeader(raw)
        return OpenedHeader(raw, parsed.nonce, deriveKey(password, parsed.salt))
    } finally {
        password.fill('\u0000')
    }
}

private fun parseHeader(bytes: ByteArray): Header {
    require(bytes.size == HEADER_BYTES)
    require(bytes[8].toInt() == VERSION) { "Versión de copia no compatible." }
    var iterations = 0
    for (i in 9..12) iterations = (iterations shl 8) or (bytes[i].toInt() and 0xff)
    require(iterations == ITERATIONS) { "Parámetros de cifrado no compatibles." }
    return Header(
        bytes.copyOfRange(13, 13 + SALT_BYTES),
        bytes.copyOfRange(13 + SALT_BYTES, HEADER_BYTES)
    )
}

private fun buildHeader(salt: ByteArray, nonce: ByteArray): ByteArray {
    val bytes = ByteArray(HEADER_BYTES)
    System.arraycopy(MAGIC, 0, bytes, 0, MAGIC.size)
    bytes[8] = VERSION.toByte()
    bytes[9] = (ITERATIONS ushr 24).toByte()
    bytes[10] = (ITERATIONS ushr 16).toByte()
    bytes[11] = (ITERATIONS ushr 8).toByte()
    bytes[12] = ITERATIONS.toByte()
    System.arraycopy(salt, 0, bytes, 13, SALT_BYTES)
    System.arraycopy(nonce, 0, bytes, 13 + SALT_BYTES, NONCE_BYTES)
    return bytes
}

private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
    return try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}

private fun nonceFor(base: ByteArray, index: Long): ByteArray {
    val nonce = base.copyOf()
    for (j in 0 until 8) {
        val pos = NONCE_BYTES - 8 + j
        val mask = ((index ushr (56 - j * 8)) and 0xffL).toInt()
        nonce[pos] = (nonce[pos].toInt() xor mask).toByte()
    }
    return nonce
}

private fun aadFor(header: ByteArray, index: Long, last: Boolean): ByteArray {
    val aad = ByteArray(header.size + 9)
    System.arraycopy(header, 0, aad, 0, header.size)
    var pos = header.size
    for (j in 0 until 8) aad[pos++] = ((index ushr (56 - j * 8)) and 0xffL).toByte()
    aad[pos] = if (last) 1 else 0
    return aad
}

private fun readFully(input: InputStream, buffer: ByteArray, offset: Int, length: Int) {
    var done = 0
    while (done < length) {
        val read = input.read(buffer, offset + done, length - done)
        if (read < 0) throw IOException("Archivo truncado.")
        done += read
    }
}

private fun readInt(input: InputStream): Int {
    val bytes = ByteArray(4)
    readFully(input, bytes, 0, 4)
    return ((bytes[0].toInt() and 0xff) shl 24) or
        ((bytes[1].toInt() and 0xff) shl 16) or
        ((bytes[2].toInt() and 0xff) shl 8) or
        (bytes[3].toInt() and 0xff)
}

private class EncryptingOutputStream(private val out: OutputStream, password: CharArray) : OutputStream() {
    init {
        require(password.isNotEmpty()) { "La contraseña no puede estar vacía." }
    }

    private val salt = ByteArray(SALT_BYTES).also(RANDOM::nextBytes)
    private val baseNonce = ByteArray(NONCE_BYTES).also(RANDOM::nextBytes)
    private val key: ByteArray = try {
        deriveKey(password, salt)
    } finally {
        password.fill('\u0000')
    }
    private val header = buildHeader(salt, baseNonce)
    private val buffer = ByteArray(CHUNK_BYTES)
    private var buffered = 0
    private var index = 0L
    private var closed = false

    init {
        out.write(header)
    }

    override fun write(b: Int) {
        ensureOpen()
        if (buffered == CHUNK_BYTES) {
            writeChunk(false)
            buffered = 0
        }
        buffer[buffered++] = b.toByte()
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        ensureOpen()
        if (len == 0) return
        var pos = off
        var remaining = len
        while (remaining > 0) {
            if (buffered == CHUNK_BYTES) {
                writeChunk(false)
                buffered = 0
            }
            val take = minOf(remaining, CHUNK_BYTES - buffered)
            System.arraycopy(b, pos, buffer, buffered, take)
            buffered += take
            pos += take
            remaining -= take
        }
    }

    private fun writeChunk(last: Boolean) {
        val encrypted = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_BITS, nonceFor(baseNonce, index))
            )
            cipher.updateAAD(aadFor(header, index, last))
            cipher.doFinal(buffer, 0, buffered)
        } catch (e: GeneralSecurityException) {
            throw IOException("No se pudo cifrar la copia.", e)
        }
        out.write(if (last) 1 else 0)
        out.write(encrypted.size ushr 24)
        out.write(encrypted.size ushr 16)
        out.write(encrypted.size ushr 8)
        out.write(encrypted.size)
        out.write(encrypted)
        index++
    }

    private fun ensureOpen() {
        if (closed) throw IOException("Flujo cerrado.")
    }

    fun finish() {
        if (closed) return
        try {
            writeChunk(true)
            out.flush()
        } finally {
            key.fill(0)
            closed = true
        }
    }

    fun abort() {
        if (closed) return
        key.fill(0)
        closed = true
    }

    override fun flush() {
        if (!closed) out.flush()
    }

    override fun close() = finish()
}

private class DecryptingInputStream(private val input: InputStream, password: CharArray) : InputStream() {
    private val opened = openHeader(input, password)
    private val header = opened.header
    private val baseNonce = opened.nonce
    private val key = opened.key
    private val buffer = ByteArray(CHUNK_BYTES)
    private var buffered = 0
    private var pos = 0
    private var index = 0L
    private var finished = false
    private var trailingChecked = false
    private var closed = false

    private fun loadNext() {
        val flag = input.read()
        if (flag < 0) throw IOException("Archivo truncado.")
        if (flag != 0 && flag != 1) throw IOException("Archivo alterado.")
        val last = flag == 1
        val length = readInt(input)
        if (last) {
            if (length !in TAG_BYTES..(CHUNK_BYTES + TAG_BYTES)) throw IOException("Archivo alterado.")
        } else {
            if (length != CHUNK_BYTES + TAG_BYTES) throw IOException("Archivo alterado.")
        }
        val encrypted = ByteArray(length)
        readFully(input, encrypted, 0, length)
        val decrypted = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_BITS, nonceFor(baseNonce, index))
            )
            cipher.updateAAD(aadFor(header, index, last))
            cipher.doFinal(encrypted)
        } catch (e: AEADBadTagException) {
            throw BackupPasswordException("Contraseña incorrecta o archivo alterado.")
        } catch (e: GeneralSecurityException) {
            throw IOException("No se pudo descifrar la copia.", e)
        }
        System.arraycopy(decrypted, 0, buffer, 0, decrypted.size)
        buffered = decrypted.size
        pos = 0
        index++
        if (last) finished = true
    }

    private fun ensureData(): Boolean {
        while (pos >= buffered) {
            if (finished) {
                if (!trailingChecked) {
                    trailingChecked = true
                    if (input.read() != -1) throw IOException("Archivo alterado.")
                }
                return false
            }
            loadNext()
        }
        return true
    }

    override fun read(): Int {
        if (closed) throw IOException("Flujo cerrado.")
        if (pos >= buffered && !ensureData()) return -1
        return buffer[pos++].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (closed) throw IOException("Flujo cerrado.")
        if (len == 0) return 0
        if (pos >= buffered && !ensureData()) return -1
        val take = minOf(len, buffered - pos)
        System.arraycopy(buffer, pos, b, off, take)
        pos += take
        return take
    }

    override fun close() {
        if (closed) return
        closed = true
        key.fill(0)
        input.close()
    }
}
