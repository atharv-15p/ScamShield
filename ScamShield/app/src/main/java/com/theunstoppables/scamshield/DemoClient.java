package com.theunstoppables.scamshield;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.*;
import javax.net.ssl.*;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;

final class DemoClient {
    private final String url;
    private final X509Certificate pinned;
    private final SSLSocketFactory tls;
    private volatile String token="";
    private volatile boolean closed;
    DemoClient(Context app,String ip)throws Exception{
        if(!ip.matches("(?:10|192\\.168|172\\.(?:1[6-9]|2\\d|3[01]))\\.[0-9.]+")||ip.split("\\.",-1).length!=4)
            throw new IOException();
        for(String part:ip.split("\\."))if(Integer.parseInt(part)>255||!String.valueOf(Integer.parseInt(part)).equals(part))throw new IOException();
        url="https://"+ip+":8790/";
        try(InputStream input=app.getAssets().open("review.cer")){
            pinned=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(input);
        }
        KeyStore store=KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null,null);store.setCertificateEntry("demo",pinned);
        TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext ctx=SSLContext.getInstance("TLS");
        ctx.init(null,trust.getTrustManagers(),null);
        tls=ctx.getSocketFactory();
    }
    JSONObject request(String route,String... args)throws Exception{
        if(closed&&!route.equals("logout"))throw new IOException();
        JSONObject data=new JSONObject();
        for(int i=0;i<args.length;i+=2)data.put(args[i],args[i+1]);
        HttpsURLConnection c=(HttpsURLConnection)new URL(url+route).openConnection(Proxy.NO_PROXY);
        try{
            c.setSSLSocketFactory(tls);
            // The demo moves between Wi-Fi networks. Authenticate the exact bundled certificate.
            c.setHostnameVerifier((host,session)->{
                try{return pinned.equals(session.getPeerCertificates()[0]);}
                catch(Exception e){return false;}
            });
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(4500);c.setReadTimeout(4500);
            c.setRequestMethod("POST");c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");
            if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
            byte[] payload=data.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(payload.length);
            try(OutputStream out=c.getOutputStream()){out.write(payload);}
            int status=c.getResponseCode();
            if(status!=200)return new JSONObject().put("status",status);
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){
                JSONObject result=new JSONObject(reader.readLine());
                if(route.equals("login"))token=result.getString("token");
                return result;
            }
        }finally{c.disconnect();}
    }
    void close(){
        closed=true;
        try{if(!token.isEmpty())request("logout");}catch(Exception ignored){}
        token="";
    }
}
