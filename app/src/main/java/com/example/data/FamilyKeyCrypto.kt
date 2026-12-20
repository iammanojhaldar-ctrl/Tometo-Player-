package com.example.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

// No plaintext or private key is sent to the cloud.
data class FamilyRecipient(val id:String,val publicKey:String,val label:String)
data class FamilyShare(val sender:String,val email:String,val grantedAt:String)
data class FamilyStatus(val admin:Boolean,val recipient:FamilyRecipient?,val shared:Boolean,
    val lastReveal:String?,val shares:List<FamilyShare>) {
    companion object {
        fun parse(doc:JSONObject):FamilyStatus {
            val r=doc.optJSONObject("recipient")?.let {
                FamilyRecipient(it.getString("id"),it.getString("public_key"),it.getString("label"))
            }
            val rows=doc.getJSONArray("shares")
            return FamilyStatus(doc.getBoolean("admin"),r,doc.getBoolean("shared"),
                if(doc.isNull("last_reveal")) null else doc.getString("last_reveal"),
                (0 until rows.length()).map { i -> rows.getJSONObject(i).let {
                    FamilyShare(it.getString("sender"),it.getString("email"),it.getString("granted_at"))
                } })
        }
    }
}

internal object FamilyKeyCrypto {
    private fun store()=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun alias(uid:String)="tometo_family_v1_"+java.util.UUID.fromString(uid).toString()
    private fun b64(v:ByteArray)=Base64.encodeToString(v,Base64.NO_WRAP)
    private fun un64(v:String)=Base64.decode(v,Base64.NO_WRAP)
    private fun aad(sender:String,recipient:String,provider:String):ByteArray {
        require(provider in setOf("gemini","openrouter"))
        return "tometo-family-$provider-v1:$sender:$recipient".toByteArray(Charsets.UTF_8)
    }
    private fun oaep()=OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT)
    fun publicKey(uid:String):String {
        val a=alias(uid)
        val ks=store()
        if(!ks.containsAlias(a)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(a,KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(3072)
                    .setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA1)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP).build())
            }.generateKeyPair()
        }
        return b64(store().getCertificate(a).publicKey.encoded)
    }
    fun encrypt(sender:String,recipient:FamilyRecipient,value:String,provider:String="gemini"):String {
        require(value.matches(Regex("[A-Za-z0-9_-]{16,512}")))
        val publicKey=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(un64(recipient.publicKey))) as RSAPublicKey
        require(publicKey.modulus.bitLength()==3072)
        val raw=ByteArray(32).also{SecureRandom().nextBytes(it)}
        val nonce=ByteArray(12).also{SecureRandom().nextBytes(it)}
        val plain=value.toByteArray(Charsets.UTF_8)
        try {
            val rsa=Cipher.getInstance("RSA/ECB/OAEPPadding")
            rsa.init(Cipher.ENCRYPT_MODE,publicKey,oaep())
            val wrapped=rsa.doFinal(raw)
            val aes=Cipher.getInstance("AES/GCM/NoPadding")
            aes.init(Cipher.ENCRYPT_MODE,SecretKeySpec(raw,"AES"),GCMParameterSpec(128,nonce))
            aes.updateAAD(aad(sender,recipient.id,provider))
            return "v1."+b64(wrapped+nonce+aes.doFinal(plain))
        } finally { raw.fill(0);plain.fill(0) }
    }
    fun decrypt(sender:String,recipient:String,envelope:String,provider:String="gemini"):String {
        require(envelope.startsWith("v1."))
        val bytes=un64(envelope.drop(3))
        require(bytes.size in 428..2048)
        val privateKey=store().getKey(alias(recipient),null) as? java.security.PrivateKey
            ?: error("family_device")
        val rsa=Cipher.getInstance("RSA/ECB/OAEPPadding")
        rsa.init(Cipher.DECRYPT_MODE,privateKey,oaep())
        val raw=rsa.doFinal(bytes.copyOfRange(0,384))
        try {
            val aes=Cipher.getInstance("AES/GCM/NoPadding")
            aes.init(Cipher.DECRYPT_MODE,SecretKeySpec(raw,"AES"),GCMParameterSpec(128,bytes.copyOfRange(384,396)))
            aes.updateAAD(aad(sender,recipient,provider))
            val plain=aes.doFinal(bytes.copyOfRange(396,bytes.size))
            try { return String(plain,Charsets.UTF_8) } finally { plain.fill(0) }
        } finally { raw.fill(0) }
    }
}
