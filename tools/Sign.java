import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
class Sign {
 public static void main(String[] args) throws Exception {
  KeyStore ks=KeyStore.getInstance("PKCS12");
  char[] pw="android".toCharArray();
  try(var stream=new FileInputStream(args[2])){ks.load(stream,pw);}
  var pk=(PrivateKey)ks.getKey("androiddebugkey",pw);
  var cert=(X509Certificate)ks.getCertificate("androiddebugkey");
  var signer=new ApkSigner.SignerConfig.Builder("ANDROIDDEBUG",pk,List.of(cert)).build();
  new ApkSigner.Builder(List.of(signer)).setInputApk(new File(args[0])).setOutputApk(new File(args[1])).setMinSdkVersion(24).setV1SigningEnabled(false).setV2SigningEnabled(true).setV3SigningEnabled(true).build().sign();
  var result=new ApkVerifier.Builder(new File(args[1])).setMinCheckedPlatformVersion(24).build().verify();
  System.out.println("verified="+result.isVerified()+" v2="+result.isVerifiedUsingV2Scheme()+" v3="+result.isVerifiedUsingV3Scheme());
  for(var err:result.getErrors())System.out.println(err);
  if(!result.isVerified()||!result.isVerifiedUsingV2Scheme())System.exit(1);
 }
}
