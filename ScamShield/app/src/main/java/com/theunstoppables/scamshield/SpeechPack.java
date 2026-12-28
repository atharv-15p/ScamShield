package com.theunstoppables.scamshield;

import java.io.*;

import java.util.zip.*;


/** Extract the selected signed APK asset to app-private storage. */
final class SpeechPack {
    interface Progress { void update(int mb); }
    static File folder(File base,int lang){
        if(lang!=1&&lang!=2)throw new IllegalArgumentException();
        return new File(base,lang==1?"vosk-model-small-hi-0.22":"vosk-model-small-te-0.42");
    }
    static boolean ready(File dir){return new File(dir,".ready").isFile();}
    private static void discard(File f)throws IOException{
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)discard(child);
        if(f.exists()&&!f.delete())throw new IOException();
    }
    static void install(File dir,InputStream raw,Progress progress)throws IOException{
        File tmp=new File(dir.getParentFile(),dir.getName()+".partial");
        discard(tmp);
        if(!tmp.mkdirs())throw new IOException();
        String prefix=dir.getName()+"/";
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FilterInputStream(raw){
            int bytes;
            public int read(byte[] b,int offset,int len)throws IOException{
                int n=super.read(b,offset,len);
                if(n>0){
                    int prev=bytes/1048576;bytes+=n;
                    if(bytes>100*1048576)throw new IOException();
                    if(bytes/1048576!=prev)progress.update(bytes/1048576);
                }
                return n;
            }
        },65536))){
            byte[] buf=new byte[65536];int total=0,count=0;
            for(ZipEntry entry;(entry=zip.getNextEntry())!=null;){
                String name=entry.getName();
                if(++count>256||!name.startsWith(prefix)||name.contains("..")||name.indexOf(92)>=0)throw new IOException();
                if(entry.isDirectory())continue;
                File dest=new File(tmp,name.substring(prefix.length()));
                if(!dest.getCanonicalPath().startsWith(tmp.getCanonicalPath()+File.separator)||dest.exists())throw new IOException();
                File parent=dest.getParentFile();
                if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException();
                try(OutputStream out=new FileOutputStream(dest)){
                    for(int n;(n=zip.read(buf))!=-1;){
                        total+=n;if(total>240*1048576)throw new IOException();
                        out.write(buf,0,n);
                    }
                }
            }
            for(String path:new String[]{"am/final.mdl","conf/mfcc.conf","conf/model.conf","graph/HCLr.fst","graph/Gr.fst"})
                if(new File(tmp,path).length()==0)throw new IOException();
            if(!new File(tmp,".ready").createNewFile()||!tmp.renameTo(dir))throw new IOException();
        }finally{if(tmp.exists())discard(tmp);}
    }
}
