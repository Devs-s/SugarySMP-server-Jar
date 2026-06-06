package net.fabricmc.installer.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.Proxy.Type;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class HttpClient {
   private static volatile Proxy lastSuccessfulProxy;
   private static final List<ProxySupplier> PROXIES = Arrays.asList((uri) -> Collections.singletonList(Proxy.NO_PROXY), (uri) -> ProxySelector.getDefault().select(uri), HttpClient::getEnvironmentProxies);
   private static final int HTTP_TIMEOUT_MS = 8000;

   private HttpClient() {
   }

   public static String readString(URL url) throws IOException {
      return (String)tryWithProxies(url, Utils::readString);
   }

   public static void downloadFile(URL url, Path path) throws IOException {
      try {
         tryWithProxies(url, (in) -> {
            Files.createDirectories(path.getParent());
            Files.copy(in, path, new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
            return null;
         });
      } catch (Throwable var5) {
         try {
            Files.deleteIfExists(path);
         } catch (Throwable t2) {
            var5.addSuppressed(t2);
         }

         throw var5;
      }
   }

   private static InputStream openUrl(URL url, Proxy proxy) throws IOException {
      HttpURLConnection conn = (HttpURLConnection)url.openConnection(proxy);
      conn.setConnectTimeout(8000);
      conn.setReadTimeout(8000);
      conn.connect();
      int responseCode = conn.getResponseCode();
      if (responseCode >= 200 && responseCode < 300) {
         return conn.getInputStream();
      } else {
         throw new IOException("HTTP request to " + url + " failed: " + responseCode);
      }
   }

   private static List<Proxy> getEnvironmentProxies(URI uri) {
      ArrayList<Proxy> proxies = new ArrayList();
      String httpProxy = System.getenv("HTTP_PROXY");
      if (httpProxy == null) {
         httpProxy = System.getenv("http_proxy");
      }

      if (httpProxy != null) {
         try {
            proxies.add(parseProxy(httpProxy));
         } catch (URISyntaxException var6) {
            System.err.println("Invalid HTTP_PROXY environment variable: " + httpProxy);
         }
      }

      String httpsProxy = System.getenv("HTTPS_PROXY");
      if (httpsProxy != null) {
         try {
            proxies.add(parseProxy(httpsProxy));
         } catch (URISyntaxException var5) {
            System.err.println("Invalid HTTPS_PROXY environment variable: " + httpsProxy);
         }
      }

      return proxies;
   }

   private static Proxy parseProxy(String str) throws URISyntaxException {
      URI uri = new URI(str);
      String host = uri.getHost();
      int port = uri.getPort() == -1 ? 80 : uri.getPort();
      return new Proxy(Type.HTTP, new InetSocketAddress(host, port));
   }

   private static <T> T tryWithProxies(URL url, Handler<T> handler) throws IOException {
      URI uri;
      try {
         uri = url.toURI();
      } catch (URISyntaxException e) {
         throw new IOException(e.getMessage(), e);
      }

      Set<Proxy> attemptedProxies = new HashSet();
      IOException exception = null;
      if (lastSuccessfulProxy != null) {
         attemptedProxies.add(lastSuccessfulProxy);

         try {
            InputStream is = openUrl(url, lastSuccessfulProxy);

            Object var22;
            try {
               var22 = handler.read(is);
            } catch (Throwable var19) {
               if (is != null) {
                  try {
                     is.close();
                  } catch (Throwable var15) {
                     var19.addSuppressed(var15);
                  }
               }

               throw var19;
            }

            if (is != null) {
               is.close();
            }

            return (T)var22;
         } catch (IOException e) {
            lastSuccessfulProxy = null;
            exception = new IOException(String.format("Request to %s failed: %s", uri, e.getMessage()), e);
         }
      }

      for(ProxySupplier proxySupplier : PROXIES) {
         for(Proxy proxy : proxySupplier.getProxies(uri)) {
            if (proxy != null && attemptedProxies.add(proxy)) {
               try {
                  InputStream is = openUrl(url, proxy);

                  T value;
                  try {
                     value = handler.read(is);
                  } catch (Throwable var17) {
                     if (is != null) {
                        try {
                           is.close();
                        } catch (Throwable var14) {
                           var17.addSuppressed(var14);
                        }
                     }

                     throw var17;
                  }

                  if (is != null) {
                     is.close();
                  }

                  lastSuccessfulProxy = proxy;
                  return value;
               } catch (IOException e) {
                  IOException ioe = new IOException(String.format("Request to %s using %s failed: %s", uri, proxy, e.getMessage()), e);
                  if (exception == null) {
                     exception = ioe;
                  } else {
                     exception.addSuppressed(ioe);
                  }
               }
            }
         }
      }

      if (exception != null) {
         throw exception;
      } else {
         throw new IllegalStateException("Did not attempt http connection");
      }
   }

   private interface Handler<T> {
      T read(InputStream var1) throws IOException;
   }

   private interface ProxySupplier {
      List<Proxy> getProxies(URI var1) throws IOException;
   }
}
