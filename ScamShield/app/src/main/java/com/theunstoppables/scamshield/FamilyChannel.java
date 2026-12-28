package com.theunstoppables.scamshield;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// One foreground receiver per private LAN device. No account, phone number or server.
public final class FamilyChannel implements AutoCloseable {
    static final int PORT=38479;
    private static final SecureRandom random=new SecureRandom();
    private final SecretKeySpec key;
    private volatile DatagramSocket receiver;
    private final Set<String> seen=new LinkedHashSet<>();
    public interface Listener {void warning(CallRisk category);}
    public static String newCode(){
        byte[] bytes=new byte[16]; random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    public FamilyChannel(String code){
        byte[] raw=Base64.getUrlDecoder().decode(code);
        if(raw.length!=16||!Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(code))
            throw new IllegalArgumentException();
        key=new SecretKeySpec(raw,"AES");
    }
    private byte[] seal(String value)throws Exception{
        byte[] iv=new byte[12];random.nextBytes(iv);
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,iv));
        byte[] body=aes.doFinal(value.getBytes(StandardCharsets.UTF_8));
        byte[] result=Arrays.copyOf(iv,iv.length+body.length);
        System.arraycopy(body,0,result,iv.length,body.length);
        return result;
    }
    private String read(DatagramPacket p){
        try{
            if(p.getLength()<28)return "";
            Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,p.getData(),0,12));
            return new String(aes.doFinal(p.getData(),12,p.getLength()-12),StandardCharsets.UTF_8);
        }catch(Exception ex){return "";}
    }
    private static DatagramPacket packet(){return new DatagramPacket(new byte[192],192);}
    public boolean send(CallRisk category){
        return send(category,PORT,null);
    }
    boolean send(CallRisk category,int port,InetAddress testTarget){
        if(category.level!=2)return false;
        try(DatagramSocket socket=new DatagramSocket()){
            Set<InetAddress> targets=new HashSet<>();
            if(testTarget!=null)targets.add(testTarget);
            else{
                socket.setBroadcast(true);
                targets.add(InetAddress.getByName("255.255.255.255"));
                for(NetworkInterface net:Collections.list(NetworkInterface.getNetworkInterfaces())){
                    if(!net.isUp()||net.isLoopback())continue;
                    for(InterfaceAddress a:net.getInterfaceAddresses())
                        if(a.getAddress().isSiteLocalAddress()&&a.getBroadcast()!=null)targets.add(a.getBroadcast());
                }
            }
            String id=UUID.randomUUID().toString();
            byte[] body=seal("v1|"+id+"|"+category.name()+"|"+System.currentTimeMillis());
            socket.setSoTimeout(600);
            for(int n=0;n<5;n++){
                for(InetAddress target:targets){
                    try{socket.send(new DatagramPacket(body,body.length,target,port));}catch(Exception ignored){}
                }
                DatagramPacket reply=packet();
                try{socket.receive(reply);if(read(reply).equals("received|"+id))return true;}
                catch(SocketTimeoutException timeout){ /* repeat with the same event id */ }
            }
        }catch(Exception ignored){}
        return false;
    }
    public synchronized int open(int port)throws SocketException{
        close();receiver=new DatagramSocket(port);return receiver.getLocalPort();
    }
    public void receive(Listener listener)throws Exception{
        DatagramSocket socket=receiver;
        while(socket!=null&&!socket.isClosed()){
            DatagramPacket p=packet();
            socket.receive(p);
            String[] fields=read(p).split("\\|");
            if(fields.length!=4||!fields[0].equals("v1"))continue;
            CallRisk category;
            try{
                long time=Long.parseLong(fields[3]),now=System.currentTimeMillis();
                if(time<now-60000||time>now+60000)continue;
                UUID.fromString(fields[1]);
                category=CallRisk.valueOf(fields[2]);
            }catch(IllegalArgumentException malformed){continue;}
            if(category.level!=2||socket!=receiver)continue;
            if(seen.add(fields[1])){
                if(seen.size()>128)seen.remove(seen.iterator().next());
                listener.warning(category);
            }
            byte[] receipt=seal("received|"+fields[1]);
            socket.send(new DatagramPacket(receipt,receipt.length,p.getSocketAddress()));
        }
    }
    public synchronized void close(){if(receiver!=null)receiver.close();receiver=null;}
}
