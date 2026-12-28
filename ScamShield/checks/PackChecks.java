package com.theunstoppables.scamshield;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public class PackChecks {
    static void install(File folder,String... files)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            for(String f:files){
                zip.putNextEntry(new ZipEntry(folder.getName()+"/"+f));
                zip.write(1);
                zip.closeEntry();
            }
        }
        SpeechPack.install(folder,new ByteArrayInputStream(bytes.toByteArray()),n->{});
    }
    public static void main(String[] args)throws Exception{
        File base=Files.createTempDirectory(Paths.get("build"),"speech-check-").toFile();
        for(int lang:new int[]{1,2}){
            File dir=SpeechPack.folder(base,lang);
            for(String file:new String[]{"../outside","am/final.mdl"}){
                try{install(dir,file);throw new AssertionError();}
                catch(IOException expected){}
                if(dir.exists()||new File(base,"outside").exists())throw new AssertionError();
            }
            install(dir,"am/final.mdl","conf/mfcc.conf","conf/model.conf","graph/HCLr.fst","graph/Gr.fst");
            if(!SpeechPack.ready(dir))throw new AssertionError();
        }
        System.out.println("PASS synthetic Hindi and Telugu model installation, incomplete and unsafe archives");
    }
}
