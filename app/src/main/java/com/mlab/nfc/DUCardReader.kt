package com.mlab.nfc

import android.nfc.tech.IsoDep
import android.os.Parcelable
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize

@Parcelize
data class CardInfo(
    val applications: List<Application> = emptyList(),
    val data: CardData? = null
) : Parcelable {
    @Parcelize
    data class Application(
        val aid: ByteArray,
        val isDecrypted: Boolean
    ) : Parcelable {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Application

            if (isDecrypted != other.isDecrypted) return false
            if (!aid.contentEquals(other.aid)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = isDecrypted.hashCode()
            result = 31 * result + aid.contentHashCode()
            return result
        }
    }
}

@Parcelize
data class CardData(
    val uid: String?,
    val date: String?,
    val duId: Long?,
    val name: String?
) : Parcelable

object DUCardReader {

    private const val TAG = "DUCardReader"

    suspend fun discoverAndReadCard(iso: IsoDep): CardInfo? = withContext(Dispatchers.IO) {
        try {
            iso.connect()
            iso.timeout = 15000

            val uidBytes = iso.tag.id
            Log.d(TAG, "UID: ${uidBytes.toHex()}")

            // Step 1: Get version info
            val getVersion = byteArrayOf(0x90.toByte(), 0x60, 0x00, 0x00, 0x00)
            var versionResp = iso.transceive(getVersion)
            Log.d(TAG, "GET_VERSION_1 → ${versionResp.toHex()}")

            // Continue reading version if needed
            while (versionResp.size >= 2 && versionResp[versionResp.size - 2] == 0x91.toByte() &&
                versionResp[versionResp.size - 1] == 0xAF.toByte()
            ) {
                val additionalFrame = byteArrayOf(0x90.toByte(), 0xAF.toByte(), 0x00, 0x00, 0x00)
                versionResp = iso.transceive(additionalFrame)
                Log.d(TAG, "GET_VERSION_CONTINUE → ${versionResp.toHex()}")
            }

            // Step 2: Select PICC
            val selectPicc =
                byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x00, 0x00, 0x00, 0x00)
            val piccResp = iso.transceive(selectPicc)
            Log.d(TAG, "SELECT_PICC → ${piccResp.toHex()}")

            if (!piccResp.isSuccess() && !piccResp.hasStatusBytes(0x91.toByte(), 0xCA.toByte())) {
                return@withContext null
            }

            // Step 3: Get applications
            val getAppIds = byteArrayOf(0x90.toByte(), 0x6A, 0x00, 0x00, 0x00)
            val appIdsResp = iso.transceive(getAppIds)
            Log.d(TAG, "GET_APP_IDS → ${appIdsResp.toHex()}")

            val applications = mutableListOf<ByteArray>()
            var decryptedAppIdIndex = -1
            if (appIdsResp.isSuccess() && appIdsResp.size > 2) {
                var i = 0
                while (i + 3 <= appIdsResp.size - 2) {
                    val aid = appIdsResp.copyOfRange(i, i + 3)
                    applications.add(aid)
                    Log.d(TAG, "Found AID: ${aid.toHex()}")
                    i += 3
                }
            }

            // Step 4: Try to read from each application
            var cardData: String? = null


            for (i in applications.indices) {
                val aid = applications[i]
                Log.d(TAG, "===== Trying AID: ${aid.toHex()} =====")

                // Select application
                val selectApp =
                    byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03) + aid + byteArrayOf(0x00)
                val appResp = iso.transceive(selectApp)
                Log.d(TAG, "SELECT_APP_${aid.toHex()} → ${appResp.toHex()}")

                if (!appResp.isSuccess()) continue

                // Get file IDs
                val getFileIds = byteArrayOf(0x90.toByte(), 0x6F, 0x00, 0x00, 0x00)
                val fileIdsResp = iso.transceive(getFileIds)
                Log.d(TAG, "GET_FILE_IDS → ${fileIdsResp.toHex()}")

                if (fileIdsResp.isSuccess() && fileIdsResp.size > 2) {
                    val fileIds = fileIdsResp.copyOfRange(0, fileIdsResp.size - 2)
                    Log.d(TAG, "Files in app: ${fileIds.toHex()}")

                    // Try to authenticate with different key numbers
                    val authenticated = tryAuthenticateWithKeyNumbers(iso)

                    if (authenticated) {
                        decryptedAppIdIndex = i
                        Log.d(TAG, "✓ Authenticated to app ${aid.toHex()}")

                        // Read each file
                        for (fileId in fileIds) {
                            Log.d(
                                TAG,
                                "Reading file ${"%02X".format(fileId)} with authentication..."
                            )
                            cardData = readFileWithContinue(iso, fileId)
                            if (!cardData.isNullOrEmpty()) {
                                Log.d(TAG, "✓✓✓ Successfully read file ${"%02X".format(fileId)}")
                                break
                            }
                        }
                    }

                    if (!cardData.isNullOrEmpty()) break
                }
            }

            iso.close()

            return@withContext CardInfo(
                applications = applications.mapIndexed { index, aid ->
                    CardInfo.Application(
                        aid = aid,
                        isDecrypted = index == decryptedAppIdIndex
                    )
                },
                data = parseCardData(cardData)
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error reading card", e)
            try {
                iso.close()
            } catch (_: Exception) {
            }
            return@withContext null
        }
    }

    private fun tryAuthenticateWithKeyNumbers(iso: IsoDep): Boolean {
        // Try DES authentication with different key numbers
        for (keyNo in 0x00..0x0F) {
            if (authenticateDes(iso, keyNo.toByte(), ByteArray(8))) {
                Log.d(TAG, "✓ Authenticated with key number: $keyNo")
                return true
            }
        }
        return false
    }

    private fun authenticateDes(iso: IsoDep, keyNo: Byte, key: ByteArray): Boolean {
        return try {
            val authCmd = byteArrayOf(0x90.toByte(), 0x0A, 0x00, 0x00, 0x01, keyNo, 0x00)
            val authResp = iso.transceive(authCmd)
            Log.d(TAG, "AUTH_DES_START_${"%02X".format(keyNo)} → ${authResp.toHex()}")

            if (authResp.size < 9 || !authResp.hasStatusBytes(0x91.toByte(), 0xAF.toByte())) {
                return false
            }

            val encRndB = authResp.copyOfRange(0, 8)

            // Use default zero key for DES authentication
            val decryptedRndB = decryptDes(encRndB, key)
            val rndA = ByteArray(8).apply { java.security.SecureRandom().nextBytes(this) }
            val rndBRotated = decryptedRndB.copyOfRange(1, 8) + byteArrayOf(decryptedRndB[0])

            val dataToEncrypt = rndA + rndBRotated
            val encryptedData = encryptDes(dataToEncrypt, key, encRndB)

            val authContinue = byteArrayOf(
                0x90.toByte(),
                0xAF.toByte(),
                0x00,
                0x00,
                0x10
            ) + encryptedData + byteArrayOf(0x00)
            val authFinal = iso.transceive(authContinue)
            Log.d(TAG, "AUTH_DES_FINAL_${"%02X".format(keyNo)} → ${authFinal.toHex()}")

            authFinal.isSuccess()
        } catch (_: Exception) {
            false
        }
    }

    private fun decryptDes(data: ByteArray, key: ByteArray): ByteArray {
        val cipher = javax.crypto.Cipher.getInstance("DES/CBC/NoPadding")
        val keySpec = javax.crypto.spec.SecretKeySpec(key, "DES")
        val ivZero = javax.crypto.spec.IvParameterSpec(ByteArray(8))
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, keySpec, ivZero)
        return cipher.doFinal(data)
    }

    private fun encryptDes(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = javax.crypto.Cipher.getInstance("DES/CBC/NoPadding")
        val keySpec = javax.crypto.spec.SecretKeySpec(key, "DES")
        val ivSpec = javax.crypto.spec.IvParameterSpec(iv)
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, keySpec, ivSpec)
        return cipher.doFinal(data)
    }

    private fun readFileWithContinue(iso: IsoDep, fileId: Byte): String? {
        return try {
            // First read attempt
            val firstRead = byteArrayOf(
                0x90.toByte(),
                0xBD.toByte(),
                0x00,
                0x00,
                0x07,
                fileId,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00
            )
            var response = iso.transceive(firstRead)
            Log.d(TAG, "READ_WITH_CONTINUE_${"%02X".format(fileId)} → ${response.toHex()}")

            var allData = ByteArray(0)

            if (response.hasStatusBytes(0x91.toByte(), 0xAF.toByte())) {
                // Multi-part response, read all parts
                allData += response.copyOfRange(0, response.size - 2)

                while (response.hasStatusBytes(0x91.toByte(), 0xAF.toByte())) {
                    val continueCmd = byteArrayOf(0x90.toByte(), 0xAF.toByte(), 0x00, 0x00, 0x00)
                    response = iso.transceive(continueCmd)
                    Log.d(TAG, "CONTINUE_READ_${"%02X".format(fileId)} → ${response.toHex()}")

                    if (response.size >= 2) {
                        if (response.hasStatusBytes(0x91.toByte(), 0x00.toByte())) {
                            // Success - add final data
                            allData += response.copyOfRange(0, response.size - 2)
                            break
                        } else if (response.hasStatusBytes(0x91.toByte(), 0xAF.toByte())) {
                            // More data available
                            allData += response.copyOfRange(0, response.size - 2)
                        }
                    }
                }
            } else if (response.isSuccess() && response.size > 2) {
                allData = response.copyOfRange(0, response.size - 2)
            }

            if (allData.isNotEmpty()) {
                val text = String(allData, Charsets.UTF_8).trim()
                Log.d(TAG, "✓ Complete file data (${allData.size} bytes): ${text.take(100)}...")
                return text
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error reading file with continue", e)
            null
        }
    }

    private fun parseCardData(fullText: String?): CardData? {
        if (fullText.isNullOrEmpty()) return null

        return try {
            val cleanText = fullText.replace("\u0000", "").trim()
            val segments = cleanText.split("<<")

            var uid: String? = null
            var date: String? = null
            var duid: Long? = null
            var name: String? = null

            if (segments.isNotEmpty()) uid = segments.first()
            if (segments.size >= 2) date = segments[1]
            if (segments.size >= 3) duid = segments[2].toLongOrNull()
            if (segments.size >= 4) name = segments[3]

            Log.d(TAG, "Parsed card data - UID: $uid, Date: $date, DUID: $duid, Name: $name")

            CardData(uid = uid, date = date, duId = duid, name = name)
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing card data", e)
            null
        }
    }

    // Utility extensions
    private fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it) }

    private fun ByteArray.isSuccess(): Boolean =
        size >= 2 && this[size - 2] == 0x91.toByte() && this[size - 1] == 0x00.toByte()

    private fun ByteArray.hasStatusBytes(sw1: Byte, sw2: Byte): Boolean =
        size >= 2 && this[size - 2] == sw1 && this[size - 1] == sw2
}