package org.tactilealert.data
import android.security.keystore.*
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject
class HistoryVault {
 private val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
 private fun key():javax.crypto.SecretKey {
  val alias="tactile_history_v1"
  (store.getKey(alias,null) as? javax.crypto.SecretKey)?.let { return it }
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
   init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
  }.generateKey()
 }
 @Synchronized fun encrypt(source:String,type:String,time:Long):ByteArray {
  val plain=JSONObject().put("source",source).put("type",type).put("time",time).toString().toByteArray()
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
  return byteArrayOf(cipher.iv.size.toByte())+cipher.iv+cipher.doFinal(plain)
 }
 @Synchronized fun decrypt(bytes:ByteArray):JSONObject {
  require(bytes.isNotEmpty());val size=bytes[0].toInt();require(size in 12..16 && bytes.size>size+1)
  val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(1,size+1)))
  return JSONObject(String(cipher.doFinal(bytes.copyOfRange(size+1,bytes.size))))
 }
}
