package net.augustus.config.share;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.network.PacketThreadUtil;

/**
 * Turns a share code into a <b>link</b>: the code is uploaded to an anonymous paste host and the URL that comes
 * back is what the player hands to a friend.
 *
 * <p>WHY a link and not the bare code: a real config deflates to a few hundred thousand Base64 characters
 * (the sample config this was tested with was 256 685), which does not fit in a Discord message, cannot be
 * pasted into most chat boxes without being mangled, and is unreadable at a glance. A URL is one line, survives
 * every chat client intact, and the import dialog already knows how to resolve an {@code http(s)} link - that
 * path is {@link ConfigShareCodec#resolveAsync}, unchanged.
 *
 * <p>WHY these hosts: sharing has to work with <b>no server of our own</b> (there is none in this repository),
 * so the upload goes to public paste hosts that accept anonymous POSTs and answer with a plain URL. Two are
 * tried in order - catbox first because its links are short and readable ({@code https://files.catbox.moe/x.txt}
 * and it keeps the file indefinitely), pastes.dev second because it accepts a raw body and larger payloads
 * (verified up to 4 MB of code, i.e. above {@link ConfigShareCodec#MAX_PAYLOAD_BYTES} once Base64-encoded).
 * Both were exercised against the live services before being wired in; if one is unreachable the next one is
 * tried, and if all fail the caller falls back to the old "copy the code" behaviour, so sharing is never
 * impossible just because the network is.
 *
 * <p>WHY nothing here runs on the caller's thread: the panel calls this from the render thread. The upload runs
 * on one private daemon worker (a human shares one config at a time) and both callbacks are handed back through
 * {@link PacketThreadUtil#runOnMainThreadImmediate}, so the UI code that receives the link can touch toast
 * notifications and the clipboard exactly as if the click had produced it.
 */
public final class ConfigShareLink {
   /** Anonymous file host; the response body is the URL itself. */
   private static final String CATBOX_ENDPOINT = "https://catbox.moe/user/api.php";
   /** Raw-body paste host; the response body is JSON with a {@code key}. */
   private static final String PASTES_ENDPOINT = "https://api.pastes.dev/post";
   /**
    * pastes.dev serves the plain text at {@code api.pastes.dev/<key>} and a syntax-highlighting HTML page at
    * {@code pastes.dev/<key>}. Only the first one is handed out: the import downloads the link body and an HTML
    * page is rejected on purpose (see {@code ConfigShareCodec#downloadText}), so sharing the viewer URL would
    * produce a link our own Import refuses.
    */
   private static final String PASTES_RAW_PREFIX = "https://api.pastes.dev/";

   /**
    * Honest identification. Some paste hosts answer 403 to unknown agents, and the ones that answer at all
    * should be able to see who is uploading.
    */
   private static final String USER_AGENT = "OpenAugustus-ConfigShare/1 (+https://github.com/HitsConfigs-3/Augustus-Redesing)";

   private static final int CONNECT_TIMEOUT_MS = 10_000;
   private static final int READ_TIMEOUT_MS = 30_000;
   /** A paste host answers with a URL (or a short error), never with a body worth reading. */
   private static final int MAX_RESPONSE_CHARS = 4096;
   private static final String MULTIPART_BOUNDARY = "----OpenAugustusConfigShare1";

   /**
    * One daemon worker for uploads. Single-threaded because a player shares one config at a time and a queue is
    * cheaper than a thread pool nobody needs; daemon status means a pending upload can never keep the game
    * process alive after "quit".
    */
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "OpenAugustus-ConfigShareUpload");
      thread.setDaemon(true);
      return thread;
   });

   private ConfigShareLink() {
   }

   /**
    * Uploads a share code and reports the link it can be fetched from.
    *
    * <p>Exactly one of the two callbacks runs, on the Minecraft thread.
    *
    * @param code    a code produced by {@link ConfigShareCodec#encode}, never empty
    * @param onLink  receives an absolute {@code http(s)} URL whose body is that code
    * @param onError receives a short, user-facing Spanish sentence when no host accepted it
    */
   public static void createAsync(String code, Consumer<String> onLink, Consumer<String> onError) {
      if (code == null || code.isEmpty()) {
         post(onError, "No hay nada que compartir");
         return;
      }
      try {
         WORKER.execute(() -> {
            try {
               post(onLink, upload(code));
            } catch (Throwable failure) {
               post(onError, describe(failure));
            }
         });
      } catch (Throwable rejected) {
         // The executor is shut down (JVM exiting) or out of threads: report instead of throwing into a click.
         post(onError, "No se pudo iniciar la subida");
      }
   }

   /** Tries each host in order and returns the first usable URL. */
   private static String upload(String code) throws IOException {
      IOException firstFailure = null;
      try {
         return uploadToCatbox(code);
      } catch (IOException catboxFailure) {
         firstFailure = catboxFailure;
      }
      try {
         return uploadToPastesDev(code);
      } catch (IOException pastesFailure) {
         pastesFailure.addSuppressed(firstFailure);
         throw pastesFailure;
      }
   }

   /**
    * {@code multipart/form-data} upload, the only shape catbox's endpoint accepts: {@code reqtype=fileupload}
    * plus the code as a file part. The body is assembled in memory because the code is already in memory and
    * bounded by {@link ConfigShareCodec#MAX_PAYLOAD_BYTES} going in.
    */
   private static String uploadToCatbox(String code) throws IOException {
      byte[] body = multipartBody(code);
      HttpURLConnection connection = null;
      try {
         connection = (HttpURLConnection)new URL(CATBOX_ENDPOINT).openConnection();
         connection.setRequestMethod("POST");
         connection.setDoOutput(true);
         connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
         connection.setReadTimeout(READ_TIMEOUT_MS);
         connection.setRequestProperty("User-Agent", USER_AGENT);
         connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + MULTIPART_BOUNDARY);
         connection.setFixedLengthStreamingMode(body.length);
         try (OutputStream out = connection.getOutputStream()) {
            out.write(body);
         }
         String response = readResponse(connection);
         String url = requireHttpUrl(response);
         if (url == null) {
            throw new IOException("catbox: " + shorten(response));
         }
         return url;
      } finally {
         if (connection != null) {
            connection.disconnect();
         }
      }
   }

   private static byte[] multipartBody(String code) {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream(code.length() + 512);
      writeAscii(buffer, "--" + MULTIPART_BOUNDARY + "\r\n");
      writeAscii(buffer, "Content-Disposition: form-data; name=\"reqtype\"\r\n\r\n");
      writeAscii(buffer, "fileupload\r\n");
      writeAscii(buffer, "--" + MULTIPART_BOUNDARY + "\r\n");
      writeAscii(buffer, "Content-Disposition: form-data; name=\"fileToUpload\"; filename=\"config.aug1\"\r\n");
      writeAscii(buffer, "Content-Type: text/plain\r\n\r\n");
      writeAscii(buffer, code);
      writeAscii(buffer, "\r\n--" + MULTIPART_BOUNDARY + "--\r\n");
      return buffer.toByteArray();
   }

   /** Raw-body upload; the {@code key} in the JSON answer is the id of the paste. */
   private static String uploadToPastesDev(String code) throws IOException {
      byte[] body = code.getBytes(StandardCharsets.UTF_8);
      HttpURLConnection connection = null;
      try {
         connection = (HttpURLConnection)new URL(PASTES_ENDPOINT).openConnection();
         connection.setRequestMethod("POST");
         connection.setDoOutput(true);
         connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
         connection.setReadTimeout(READ_TIMEOUT_MS);
         connection.setRequestProperty("User-Agent", USER_AGENT);
         connection.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
         connection.setFixedLengthStreamingMode(body.length);
         try (OutputStream out = connection.getOutputStream()) {
            out.write(body);
         }
         String response = readResponse(connection);
         String key = pasteKey(response);
         if (key == null) {
            throw new IOException("pastes.dev: " + shorten(response));
         }
         return PASTES_RAW_PREFIX + key;
      } finally {
         if (connection != null) {
            connection.disconnect();
         }
      }
   }

   /** Extracts {@code key} from the upload answer, or {@code null} when the answer is not that JSON. */
   private static String pasteKey(String response) {
      String trimmed = response == null ? "" : response.trim();
      if (!trimmed.startsWith("{")) {
         return null;
      }
      try {
         JsonObject json = new JsonParser().parse(trimmed).getAsJsonObject();
         JsonElement key = json.get("key");
         if (key == null || key.isJsonNull()) {
            return null;
         }
         String value = key.getAsString().trim();
         return value.matches("[A-Za-z0-9_-]{4,64}") ? value : null;
      } catch (Throwable notJson) {
         return null;
      }
   }

   /**
    * Reads at most {@link #MAX_RESPONSE_CHARS} of the response, on any status.
    *
    * <p>WHY the body is read even for a non-2xx status: these hosts explain refusals in the body
    * ("File too large", rate limit text), and that sentence is what the player needs to see instead of a bare
    * status code.
    */
   private static String readResponse(HttpURLConnection connection) throws IOException {
      int status = connection.getResponseCode();
      InputStream stream;
      try {
         stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
      } catch (IOException noStream) {
         stream = connection.getErrorStream();
      }
      String body = stream == null ? "" : readBounded(stream);
      if (status < 200 || status >= 300) {
         throw new IOException("HTTP " + status + (body.isEmpty() ? "" : " " + shorten(body)));
      }
      return body;
   }

   private static String readBounded(InputStream in) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[1024];
      int read;
      try (InputStream stream = in) {
         while ((read = stream.read(buffer)) > 0) {
            out.write(buffer, 0, read);
            if (out.size() >= MAX_RESPONSE_CHARS) {
               break;
            }
         }
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
   }

   /** The trimmed response when it is an absolute http(s) URL, else {@code null}. */
   private static String requireHttpUrl(String response) {
      String trimmed = response == null ? "" : response.trim();
      if (trimmed.length() < 12 || trimmed.length() > 2048) {
         return null;
      }
      String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
         return null;
      }
      // A URL is one line: anything with whitespace in it is a paste host explaining a refusal.
      for (int i = 0; i < trimmed.length(); i++) {
         if (Character.isWhitespace(trimmed.charAt(i))) {
            return null;
         }
      }
      return trimmed;
   }

   private static void writeAscii(ByteArrayOutputStream buffer, String text) {
      byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
      buffer.write(bytes, 0, bytes.length);
   }

   /** Keeps one host's refusal inside a toast instead of dumping a whole HTML error page into it. */
   private static String shorten(String text) {
      if (text == null) {
         return "";
      }
      String single = text.trim().replaceAll("\\s+", " ");
      return single.length() <= 90 ? single : single.substring(0, 87) + "...";
   }

   /** The one line the panel shows when both hosts refused. */
   private static String describe(Throwable failure) {
      String message = failure == null ? null : failure.getMessage();
      if (message == null || message.isEmpty()) {
         return "No se pudo crear el enlace de la config";
      }
      return "No se pudo crear el enlace (" + shorten(message) + ")";
   }

   private static void post(Consumer<String> sink, String value) {
      PacketThreadUtil.runOnMainThreadImmediate(() -> sink.accept(value));
   }
}