package br.sentinel.camera;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
final class DeviceStore {
    private static final String ALIAS="sentinel_device_v6";
    static SecretKey key() throws Exception {KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(ALIAS)){KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();}return (SecretKey)ks.getKey(ALIAS,null);}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("sentinel_secure_v6",Context.MODE_PRIVATE);}
    static JSONObject read(Context c,String base) throws Exception {String value=prefs(c).getString(base,null);if(value==null)return null;String[] p=value.split(":",2);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));cipher.updateAAD(base.getBytes(StandardCharsets.UTF_8));return new JSONObject(new String(cipher.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),StandardCharsets.UTF_8));}
    static void write(Context c,String base,String id,String owner) throws Exception {Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(base.getBytes(StandardCharsets.UTF_8));byte[] enc=cipher.doFinal(new JSONObject().put("id",id).put("owner",owner).toString().getBytes(StandardCharsets.UTF_8));if(!prefs(c).edit().putString(base,Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(enc,Base64.NO_WRAP)).commit())throw new IllegalStateException("Vínculo não salvo");}
    static boolean linked(Context c,String base){return prefs(c).contains(base);}
    static void clear(Context c,String base){prefs(c).edit().remove(base).commit();}
}
