// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.WString

/**
 * Seals each value with the Windows Data Protection API, bound to the current Windows user and to
 * the store's [name] and setting key (via optional entropy). No key material is stored by Campfire.
 */
internal class WindowsDpapiVault(
  name: String,
) : DesktopSecretVault {

  private val appEntropy = "app.campfire.desktop.$name\u0000".encodeToByteArray()
  private val description = WString("Campfire $name")

  private val advapi32: DpapiLibrary by lazy { Native.load("advapi32", DpapiLibrary::class.java) }
  private val kernel32: LocalMemoryLibrary by lazy { Native.load("kernel32", LocalMemoryLibrary::class.java) }

  override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
    val input = blob(plaintext)
    val entropy = blob(appEntropy + associatedData)
    val output = DataBlob()
    if (!advapi32.CryptProtectData(input, description, entropy, null, null, FLAGS, output)) {
      throw IllegalStateException(
        "Windows DPAPI could not encrypt desktop secrets (error ${Native.getLastError()})",
      )
    }
    return try {
      output.pbData!!.getByteArray(0, output.cbData)
    } finally {
      output.pbData?.let { kernel32.LocalFree(it) }
    }
  }

  override fun unseal(ciphertext: ByteArray, associatedData: ByteArray): ByteArray? {
    val input = blob(ciphertext)
    val entropy = blob(appEntropy + associatedData)
    val output = DataBlob()
    if (!advapi32.CryptUnprotectData(input, null, entropy, null, null, FLAGS, output)) return null
    return try {
      output.pbData!!.getByteArray(0, output.cbData)
    } finally {
      output.pbData?.let { kernel32.LocalFree(it) }
    }
  }

  private fun blob(bytes: ByteArray): DataBlob {
    val buffer = Memory(bytes.size.toLong().coerceAtLeast(1L))
    buffer.write(0, bytes, 0, bytes.size)
    return DataBlob().apply {
      cbData = bytes.size
      pbData = buffer
    }
  }

  private companion object {
    const val FLAGS = 0x1 // CRYPTPROTECT_UI_FORBIDDEN; default scope is CRYPTPROTECT_LOCAL_USER
  }
}

internal interface DpapiLibrary : Library {
  fun CryptProtectData(
    pDataIn: DataBlob,
    szDataDescr: WString?,
    pOptionalEntropy: DataBlob?,
    pvReserved: Pointer?,
    pPromptStruct: Pointer?,
    dwFlags: Int,
    pDataOut: DataBlob,
  ): Boolean

  fun CryptUnprotectData(
    pDataIn: DataBlob,
    ppszDataDescr: Pointer?,
    pOptionalEntropy: DataBlob?,
    pvReserved: Pointer?,
    pPromptStruct: Pointer?,
    dwFlags: Int,
    pDataOut: DataBlob,
  ): Boolean
}

internal interface LocalMemoryLibrary : Library {
  fun LocalFree(hMem: Pointer): Pointer?
}

/** DATA_BLOB from wincrypt.h. */
internal class DataBlob : Structure() {
  @JvmField
  var cbData: Int = 0

  @JvmField
  var pbData: Pointer? = null

  override fun getFieldOrder(): List<String> = listOf("cbData", "pbData")
}
