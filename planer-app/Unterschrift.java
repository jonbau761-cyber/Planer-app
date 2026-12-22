import java.io.*;import java.nio.file.*;import java.security.*;import java.util.*;
/** java Unterschrift.java schluessel.jks passwort seite.html stand mindestversion ziel.upd */
class Unterschrift{public static void main(String[] a)throws Exception{
 KeyStore k=KeyStore.getInstance(new File(a[0]),a[1].toCharArray());ByteArrayOutputStream o=new ByteArrayOutputStream();
 o.write(("PLANER1 "+Long.parseLong(a[3])+" "+Integer.parseInt(a[4])+"\n").getBytes("UTF-8"));o.write(Files.readAllBytes(Paths.get(a[2])));byte[] d=o.toByteArray();
 Signature s=Signature.getInstance("SHA256withRSA");s.initSign((PrivateKey)k.getKey("planer",a[1].toCharArray()));s.update(d);
 try(OutputStream z=new FileOutputStream(a[5])){z.write((Base64.getEncoder().encodeToString(s.sign())+"\n").getBytes("UTF-8"));z.write(d);}}}
