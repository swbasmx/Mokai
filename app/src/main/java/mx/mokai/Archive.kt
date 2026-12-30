package mx.mokai

import java.io.*
import java.util.UUID
import java.util.zip.CRC32

// Length-prefixed blocks keep photo memory bounded even on a 32-bit device.
private const val HEADER = "MOKAI-1"
private const val MAX_BOOK = 8 * 1024 * 1024
private const val MAX_IMAGE = 3 * 1024 * 1024
private const val MAX_IMAGES = 256L * 1024 * 1024

private fun DataOutputStream.block(bytes: ByteArray, max: Int) {
    require(bytes.size in 1..max)
    writeInt(bytes.size)
    writeLong(CRC32().apply { update(bytes) }.value)
    write(bytes)
}

private fun DataInputStream.block(max: Int): ByteArray {
    val length = readInt()
    require(length in 1..max)
    val check = readLong()
    val bytes = ByteArray(length)
    readFully(bytes)
    require(CRC32().apply { update(bytes) }.value == check)
    return bytes
}

internal fun exportArchive(book: Book, stream: OutputStream) {
    val out = DataOutputStream(stream)
    out.writeUTF(HEADER)
    fun portable(a: Account) = a.copy(photo = if (a.photo.isEmpty()) "" else "jpeg")
    val portable = book.copy(accounts = book.accounts.map(::portable), trash = book.trash.map { it.copy(data = portable(it.data)) })
    out.block(encodeBook(portable).toByteArray(), MAX_BOOK)
    var total = 0L
    for (account in book.accounts + book.trash.map { it.data }) {
        if (account.photo.isEmpty()) continue
        val file = File(account.photo)
        require(file.length() in 1L..MAX_IMAGE.toLong())
        total += file.length()
        require(total <= MAX_IMAGES)
        out.block(file.readBytes(), MAX_IMAGE)
    }
    out.flush()
}

internal fun readArchive(stream: InputStream, directory: File, validatePhoto: (ByteArray) -> Unit): Book {
    val input = DataInputStream(stream)
    require(input.readUTF() == HEADER)
    val book = decodeBook(String(input.block(MAX_BOOK), Charsets.UTF_8))
    require(book.theme in 0..2)
    val files = mutableListOf<File>()
    val ids = mutableSetOf<String>("home", "settings")
    var total = 0L
    try {
        val accounts = (book.accounts + book.trash.map { it.data }).mapIndexed { index, a ->
            val active = index < book.accounts.size
            require(a.name.isNotBlank() && a.id.isNotBlank() && a.id !in listOf("home", "settings"))
            if (active) require(ids.add(a.id))
            require(a.goal in 0..9_999_999_999_999L && (!active || a.balance >= 0))
            require(a.sections.distinct().size == a.sections.size)
            val movements = mutableSetOf<String>()
            for (e in a.entries) {
                require(e.amount in -999_999_999_999_999L..999_999_999_999_999L && e.amount != 0L)
                require(e.id.isNotBlank() && movements.add(e.id))
                require(a.kind != Kind.PROJECT || e.amount > 0L)
            }
            if (a.photo.isEmpty()) return@mapIndexed a
            require(a.photo == "jpeg")
            val bytes = input.block(MAX_IMAGE)
            total += bytes.size
            require(total <= MAX_IMAGES)
            validatePhoto(bytes)
            val photo = File(directory, "cover_${UUID.randomUUID()}.jpg")
            files += photo
            photo.writeBytes(bytes)
            a.copy(photo = photo.absolutePath)
        }
        require(input.read() == -1)
        return book.copy(accounts = accounts.take(book.accounts.size), trash = book.trash.mapIndexed { i, removed ->
            removed.copy(data = accounts[book.accounts.size+i])
        }).purge()
    } catch (failure: Throwable) {
        files.forEach { it.delete() }
        throw failure
    }
}
