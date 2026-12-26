package io.github.asxcro.watcher;

import android.content.res.AssetManager;
import java.io.*;
import java.util.zip.*;
import org.tukaani.xz.XZInputStream;

/** Only packaged, build-verified archives are read here. */
final class StudioLibrary {
    static InputStream open(AssetManager assets,String name) throws IOException {
        if(!name.startsWith("studio/"))return assets.open(name+".hwt");
        String id=name.substring(7);
        boolean arc=id.matches("Arc((0[1-9]|1[0-2])[1-9]|1[3-5](10|[1-9]))");
        if(!arc&&!id.matches("W[1-4][1-8](10|[1-9])"))throw new IOException("Unknown design");
        try(InputStream asset=assets.open(id.substring(0,arc?5:3)+".xz");
            ZipInputStream in=new ZipInputStream(new XZInputStream(asset,16384))){
            for(ZipEntry e;(e=in.getNextEntry())!=null;){
                if(!e.getName().equals(id+".hwt"))continue;
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))!=-1){
                    if(bytes.size()+n>2097152)throw new IOException("Oversized dial");
                    bytes.write(buf,0,n);
                }
                return new ByteArrayInputStream(bytes.toByteArray());
            }
        }
        throw new IOException("Missing design");
    }
}
