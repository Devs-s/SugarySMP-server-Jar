package net.fabricmc.installer;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipError;
import java.util.zip.ZipFile;
import mjson.Json;
import net.fabricmc.installer.util.Utils;

public final class LoaderVersion {
   public final String name;
   public final Path path;

   public LoaderVersion(String name) {
      this.name = name;
      this.path = null;
   }

   public LoaderVersion(Path path) throws IOException {
      try {
         ZipFile zf = new ZipFile(path.toFile());

         try {
            ZipEntry entry = zf.getEntry("fabric.mod.json");
            if (entry == null) {
               throw new FileNotFoundException("fabric.mod.json");
            }

            InputStream is = zf.getInputStream(entry);

            String modJsonContent;
            try {
               modJsonContent = Utils.readString(is);
            } catch (Throwable var10) {
               if (is != null) {
                  try {
                     is.close();
                  } catch (Throwable var9) {
                     var10.addSuppressed(var9);
                  }
               }

               throw var10;
            }

            if (is != null) {
               is.close();
            }

            this.name = Json.read(modJsonContent).at("version").asString();
         } catch (Throwable var11) {
            try {
               zf.close();
            } catch (Throwable var8) {
               var11.addSuppressed(var8);
            }

            throw var11;
         }

         zf.close();
      } catch (ZipError e) {
         throw new IOException(e);
      }

      this.path = path;
   }
}
