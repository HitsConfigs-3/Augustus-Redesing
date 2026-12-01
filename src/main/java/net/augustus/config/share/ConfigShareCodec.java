package net.augustus.config.share;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.network.PacketThreadUtil;

/**
 * Share codes for the configs tab: {@code "AUG1." + URL-safe Base64 (no padding) of the level-9 deflated
 * UTF-8 JSON of a config}.
 *
 * <p>WHY a code instead of an upload endpoint: sharing was decided to work <b>without any server</b>, so a
 * shared config has to survive as plain text inside Discord/pastebin/a DM. Deflate is what makes that
 * possible - a config document repeats the same setting names thousands of times, so it compresses by an
 * order of magnitude or more, and {@link Deflater#BEST_COMPRESSION} buys another few percent over the
 * default level at the cost of a few milliseconds once per click.
 *
 * <p>WHY the zlib envelope (plain {@code new Deflater(level)}, not {@code new Deflater(level, true)}): the
 * 2-byte header plus the Adler-32 trailer cost about seven Base64 characters, which is nothing next to the
 * code itself, and they turn "code truncated by a chat client" into a clean error instead of a half-parsed
 * config. The decoder still accepts header-less deflate so a code produced elsewhere keeps working.
 *
 * <p>WHY URL-safe Base64 without padding: the code is meant to be pasted into chat, where {@code +}, {@code /}
 * and {@code =} get mangled by linkifiers and wrapped line breaks. The decoder is deliberately laxer than the
 * encoder: it accepts either alphabet, with or without padding, with whitespace/newlines anywhere, with or
 * without the {@value #PREFIX} prefix, and it also accepts raw JSON - importing must never fail because the
 * sender used a different tool.
 *
 * <p>Everything here is pure CPU, except {@link #resolveAsync} for {@code http(s)} links, which downloads on a
 * private daemon worker thread and hands its result back on the Minecraft thread. No GL, no network and no
 * file access ever happens on the caller's thread from this class.
 */
public final class ConfigShareCodec {
   /** Prefix that marks a text as an Augustus share code (v1 of the payload layout). */
   public static final String PREFIX = "AUG1.";

   /** Hard ceiling for a decompressed config. Guards against a hand-crafted zip-bomb style code. */
   public static final int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;

   /**
    * Ceiling for the text we are willing to decode at all. Base64 of a 4 MB (incompressible) payload is
    * ~5.4 M characters, so anything beyond this cannot be a valid code and must be rejected before any
    * buffer is allocated.
    */
   private static final int MAX_TEXT_CHARS = 8 * 1024 * 1024;

   /**
    * Ceiling for a downloaded body. A URL may serve a code (Base64 of at most {@link #MAX_PAYLOAD_BYTES}) or
    * the raw JSON, so this is deliberately larger than the payload limit; the real payload limit is still
    * enforced after decoding.
    */
   private static final int MAX_DOWNLOAD_BYTES = 8 * 1024 * 1024;

   private static final int IO_BUFFER = 8192;
   private static final int CONNECT_TIMEOUT_MS = 8000;
   private static final int READ_TIMEOUT_MS = 10000;

   /**
    * One daemon worker for link imports. A single thread is enough (a human imports one config at a time) and
    * daemon status means a pending download can never keep the game process alive after "quit".
    */
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "OpenAugustus-ConfigShare");
      thread.setDaemon(true);
      return thread;
   });

   private ConfigShareCodec() {
   }

   /**
    * Encodes a config JSON document into a share code.
    *
    * @param configJson the JSON a normal config file would contain (never re-serialized here - the caller
    *                   owns the format, which is what keeps share and save byte-identical in content)
    * @return {@code "AUG1."} followed by the URL-safe, unpadded Base64 of the deflated JSON
    * @throws IllegalArgumentException if there is nothing to encode
    */
   public static String encode(String configJson) {
      if (configJson == null || configJson.trim().isEmpty()) {
         throw new IllegalArgumentException("No hay nada que compartir: la config está vacía");
      }
      byte[] packed = deflate(configJson.getBytes(StandardCharsets.UTF_8));
      return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(packed);
   }

   /**
    * Turns a pasted text into the config JSON it carries.
    *
    * <p>Accepts, in this order: raw JSON, a share code with the prefix (any case), and a bare Base64 payload
    * in either alphabet, with or without padding, with any whitespace/newlines in it.
    *
    * @return the config JSON, already validated as a JSON object
    * @throws IllegalArgumentException with a user-facing message when the text is not a usable config
    */
   public static String decodePayload(String text) {
      String trimmedInput = text == null ? "" : text.trim();
      if (trimmedInput.isEmpty()) {
         throw new IllegalArgumentException("Pega un código o una URL");
      }
      // Raw JSON pasted straight from a file: nothing to decode, only to validate. It is NOT whitespace
      // stripped - inside JSON the whitespace belongs to the values and stripping it would edit the config.
      if (trimmedInput.charAt(0) == '{') {
         return validateJson(trimmedInput);
      }
      // A code never contains meaningful whitespace, so anything the chat client added can go.
      String cleaned = stripWhitespace(trimmedInput);
      if (cleaned.isEmpty()) {
         throw new IllegalArgumentException("Pega un código o una URL");
      }
      String body = stripPrefix(cleaned);
      if (body.isEmpty()) {
         throw new IllegalArgumentException("El código está vacío después del prefijo " + PREFIX);
      }
      if (body.length() > MAX_TEXT_CHARS) {
         throw new IllegalArgumentException("El texto es demasiado largo para ser un código de config");
      }
      String json = inflateToJson(decodeBase64(body));
      return validateJson(json);
   }

   /**
    * True when the text already looks like an {@value #PREFIX} code (used to offer/validate the field before
    * the user presses Import; it does not decompress anything).
    */
   public static boolean isShareCode(String text) {
      if (text == null) {
         return false;
      }
      String trimmed = text.trim();
      if (!startsWithPrefix(trimmed)) {
         return false;
      }
      String body = stripPrefix(trimmed);
      if (body.length() < 16) {
         return false;
      }
      for (int i = 0; i < body.length(); i++) {
         char c = body.charAt(i);
         if (!isBase64Char(c) && !isWhitespace(c)) {
            return false;
         }
      }
      return true;
   }

   /**
    * True for an absolute {@code http(s)} URL. Only those two schemes are considered, so a pasted
    * {@code file:}/{@code jar:} string can never reach {@link #resolveAsync}'s downloader.
    */
   public static boolean looksLikeUrl(String text) {
      if (text == null) {
         return false;
      }
      String trimmed = text.trim();
      if (trimmed.length() < 10 || trimmed.length() > 4096) {
         return false;
      }
      String lower = trimmed.toLowerCase(Locale.ROOT);
      if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
         return false;
      }
      for (int i = 0; i < trimmed.length(); i++) {
         if (isWhitespace(trimmed.charAt(i))) {
            return false;
         }
      }
      try {
         URL url = new URL(trimmed);
         String host = url.getHost();
         return host != null && !host.isEmpty();
      } catch (Exception malformed) {
         return false;
      }
   }

   /**
    * Resolves a pasted input to config JSON, off the render thread when it needs the network.
    *
    * <p>WHY the callback contract: the HTTP body has to be read on a worker (a Discord CDN or pastebin can
    * take seconds, and a stalled socket on the render thread freezes the game), but every consumer of the
    * result - writing a config file, refreshing the list, pushing a notification - lives on the Minecraft
    * thread. So exactly one of the two sinks is invoked, always through
    * {@link PacketThreadUtil#runOnMainThreadImmediate}, which also runs inline when the caller is already on
    * that thread (the local-code path never leaves it).
    *
    * @param input   share code, raw JSON, or an {@code http(s)} URL serving either
    * @param onJson  called on the Minecraft thread with the validated config JSON
    * @param onError called on the Minecraft thread with a user-facing failure message
    */
   public static void resolveAsync(String input, Consumer<String> onJson, Consumer<String> onError) {
      if (onJson == null || onError == null) {
         throw new IllegalArgumentException("resolveAsync needs both callbacks");
      }
      String text = input == null ? "" : input.trim();
      if (text.isEmpty()) {
         post(onError, "Pega un código o una URL");
         return;
      }
      if (looksLikeUrl(text)) {
         String url = text;
         WORKER.execute(() -> {
            String result;
            try {
               result = decodePayload(downloadText(url));
            } catch (HtmlPageException html) {
               post(onError, html.getMessage());
               return;
            } catch (Throwable t) {
               post(onError, describe(t));
               return;
            }
            post(onJson, result);
         });
         return;
      }
      // Local input: decoding a few KB of Base64 is pure CPU, so doing it here avoids a pointless thread hop.
      String json;
      try {
         json = decodePayload(text);
      } catch (Throwable t) {
         post(onError, describe(t));
         return;
      }
      post(onJson, json);
   }

   // ---------------------------------------------------------------------------------------------
   // Compression / encoding
   // ---------------------------------------------------------------------------------------------

   private static byte[] deflate(byte[] raw) {
      Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
      try {
         deflater.setInput(raw);
         deflater.finish();
         ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, raw.length / 8));
         byte[] buffer = new byte[IO_BUFFER];
         while (!deflater.finished()) {
            int written = deflater.deflate(buffer);
            if (written <= 0) {
               break;
            }
            out.write(buffer, 0, written);
         }
         return out.toByteArray();
      } finally {
         deflater.end();
      }
   }

   /**
    * Inflates a payload, trying the zlib envelope we produce first and then header-less deflate.
    *
    * @param limit maximum number of decompressed bytes, enforced while inflating so a bomb never gets fully
    *              materialised
    */
   private static byte[] inflate(byte[] packed, boolean zlibEnvelope, int limit) throws DataFormatException {
      Inflater inflater = new Inflater(!zlibEnvelope);
      try {
         inflater.setInput(packed);
         ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(limit, Math.max(64, packed.length * 4)));
         byte[] buffer = new byte[IO_BUFFER];
         while (!inflater.finished()) {
            int written = inflater.inflate(buffer);
            if (written == 0) {
               if (inflater.needsInput() || inflater.needsDictionary()) {
                  break;
               }
            }
            out.write(buffer, 0, written);
            if (out.size() > limit) {
               throw new IllegalArgumentException("La config ocupa más de " + (MAX_PAYLOAD_BYTES / (1024 * 1024)) + " MB");
            }
         }
         if (out.size() == 0) {
            throw new DataFormatException("empty payload");
         }
         return out.toByteArray();
      } finally {
         inflater.end();
      }
   }

   /**
    * Best-effort decompression: zlib envelope first (what {@link #encode} produces), then header-less
    * deflate, then "the sender Base64'd plain JSON".
    *
    * <p>WHY every attempt has to look like JSON before it is accepted: a wrong interpretation does not always
    * throw - raw deflate happily "succeeds" on some byte strings and returns noise - so the shape of the
    * result is the only reliable filter, and a config is always a JSON object starting with {@code '{'}.
    */
   private static String inflateToJson(byte[] packed) {
      String zlib = tryInflate(packed, true);
      if (zlib != null) {
         return zlib;
      }
      String raw = tryInflate(packed, false);
      if (raw != null) {
         return raw;
      }
      String plain = new String(packed, StandardCharsets.UTF_8).trim();
      if (plain.startsWith("{")) {
         return plain;
      }
      throw new IllegalArgumentException("El código no se pudo descomprimir (está incompleto o dañado)");
   }

   /** One inflation attempt: the JSON-looking result, or {@code null} when this interpretation is not it. */
   private static String tryInflate(byte[] packed, boolean zlibEnvelope) {
      try {
         String inflated = new String(inflate(packed, zlibEnvelope, MAX_PAYLOAD_BYTES), StandardCharsets.UTF_8).trim();
         return inflated.startsWith("{") ? inflated : null;
      } catch (IllegalArgumentException tooLarge) {
         // Payload limit: this is not a wrong interpretation, it is a code that decodes to too much data.
         throw tooLarge;
      } catch (Exception notThisFormat) {
         return null;
      }
   }

   /**
    * Lenient Base64 decode: URL-safe or standard alphabet, padding optional, whitespace ignored, and a
    * character set check so the error says what is actually wrong ("texto extra alrededor del código").
    */
   private static byte[] decodeBase64(String body) {
      StringBuilder normalized = new StringBuilder(body.length());
      for (int i = 0; i < body.length(); i++) {
         char c = body.charAt(i);
         if (isWhitespace(c)) {
            continue;
         }
         if (c == '-') {
            c = '+';
         } else if (c == '_') {
            c = '/';
         }
         if (c == '=') {
            // Padding is re-added below, so a partial or wrong amount of it is harmless.
            continue;
         }
         if (!isBase64Char(c)) {
            throw new IllegalArgumentException("El código contiene un carácter no válido ('" + c + "'); pégalo completo y sin texto alrededor");
         }
         normalized.append(c);
      }
      int length = normalized.length();
      if (length < 8) {
         throw new IllegalArgumentException("El código es demasiado corto para ser una config");
      }
      if (length % 4 == 1) {
         throw new IllegalArgumentException("La longitud del código no es válida (Base64 cortado)");
      }
      for (int pad = (4 - length % 4) % 4; pad > 0; pad--) {
         normalized.append('=');
      }
      try {
         return Base64.getDecoder().decode(normalized.toString());
      } catch (IllegalArgumentException invalidBase64) {
         throw new IllegalArgumentException("El código no es Base64 válido (revisa que esté completo)");
      }
   }

   /**
    * Validates that the text really is a config document before anybody writes it to disk.
    *
    * <p>WHY an object and not "any JSON": a config is always a JSON object
    * ({@code {"Config_Header":…, "Configuration":…}}). Accepting an array or a bare number would only move the
    * failure to the load path, where the message is much less useful.
    */
   private static String validateJson(String text) {
      String trimmed = text == null ? "" : text.trim();
      if (trimmed.isEmpty()) {
         throw new IllegalArgumentException("El código no contiene JSON");
      }
      JsonElement element;
      try {
         element = new JsonParser().parse(trimmed);
      } catch (Throwable malformed) {
         throw new IllegalArgumentException("El JSON de la config no se pudo leer (código incompleto o dañado)");
      }
      if (element == null || !element.isJsonObject()) {
         throw new IllegalArgumentException("El contenido no es un objeto JSON de config");
      }
      return trimmed;
   }

   // ---------------------------------------------------------------------------------------------
   // HTTP (worker thread only)
   // ---------------------------------------------------------------------------------------------

   /**
    * Downloads a link body with hard bounds.
    *
    * <p>WHY plain {@link HttpURLConnection} instead of the cosmetics helper the repo already has: the import
    * accepts a URL typed by the user, so it must keep normal certificate validation (the cosmetics client
    * installs a trust-all {@code SSLSocketFactory}) and it must cap how much it reads; the shared helper has
    * neither. This uses only the JDK, so build.gradle stays untouched.
    */
   private static String downloadText(String url) throws IOException {
      HttpURLConnection connection = null;
      try {
         connection = (HttpURLConnection)new URL(url).openConnection();
         connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
         connection.setReadTimeout(READ_TIMEOUT_MS);
         connection.setInstanceFollowRedirects(true);
         connection.setRequestProperty("User-Agent", "OpenAugustus-ConfigShare/1");
         connection.setRequestProperty("Accept", "text/plain, application/json, */*");
         int status = connection.getResponseCode();
         if (status < 200 || status >= 300) {
            throw new IOException("El enlace respondió " + status + "; usa el enlace directo ('raw')");
         }
         if (connection.getContentLengthLong() > MAX_DOWNLOAD_BYTES) {
            throw new IOException("La respuesta del enlace es demasiado grande");
         }
         try (InputStream in = connection.getInputStream()) {
            byte[] bytes = readBounded(in);
            String body = new String(bytes, StandardCharsets.UTF_8);
            // A pastebin/gist "share" page is HTML, and its Base64 character check would fire on the first
            // tag, so say what actually went wrong instead of "invalid character '<'".
            if (body.trim().startsWith("<")) {
               throw new HtmlPageException("El enlace devolvió una página web, no un código; usa el enlace 'raw'");
            }
            return body;
         }
      } finally {
         if (connection != null) {
            connection.disconnect();
         }
      }
   }

   private static byte[] readBounded(InputStream in) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[IO_BUFFER];
      int read;
      while ((read = in.read(buffer)) > 0) {
         out.write(buffer, 0, read);
         if (out.size() > MAX_DOWNLOAD_BYTES) {
            throw new IOException("La respuesta del enlace es demasiado grande");
         }
      }
      return out.toByteArray();
   }

   // ---------------------------------------------------------------------------------------------
   // Helpers
   // ---------------------------------------------------------------------------------------------

   private static void post(Consumer<String> sink, String value) {
      PacketThreadUtil.runOnMainThreadImmediate(() -> sink.accept(value));
   }

   /**
    * Marker for "the link answered with a web page instead of a code". It carries the already user-facing
    * message so {@link #describe} does not wrap it in the generic "could not download" wording.
    */
   private static final class HtmlPageException extends IOException {
      HtmlPageException(String message) {
         super(message);
      }
   }

   /**
    * Turns a throwable into the one line the dialog/notification shows. {@link IllegalArgumentException} is
    * how this class reports "your text is wrong", so its message is already user-facing and passes through.
    */
   private static String describe(Throwable t) {
      if (t instanceof IllegalArgumentException && t.getMessage() != null) {
         return t.getMessage();
      }
      if (t instanceof IOException && t.getMessage() != null) {
         return "No se pudo descargar el enlace: " + t.getMessage();
      }
      String message = t == null ? null : t.getMessage();
      return message != null && !message.isEmpty() ? message : "No se pudo leer el código compartido";
   }

   private static boolean startsWithPrefix(String text) {
      return text.regionMatches(true, 0, PREFIX, 0, PREFIX.length()) || text.regionMatches(true, 0, "AUG1", 0, 4);
   }

   /** Removes {@code AUG1.}, {@code AUG1} (case-insensitive) and any separator the sender left after it. */
   private static String stripPrefix(String text) {
      if (!startsWithPrefix(text)) {
         return text;
      }
      int cut = text.regionMatches(true, 0, PREFIX, 0, PREFIX.length()) ? PREFIX.length() : 4;
      while (cut < text.length() && (isWhitespace(text.charAt(cut)) || text.charAt(cut) == '.' || text.charAt(cut) == ':')) {
         cut++;
      }
      return text.substring(cut).trim();
   }

   private static String stripWhitespace(String text) {
      StringBuilder builder = new StringBuilder(text.length());
      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (!isWhitespace(c)) {
            builder.append(c);
         }
      }
      return builder.toString();
   }

   /**
    * Whitespace and quotes are stripped before decoding: a code copied out of Discord or a JSON file often
    * arrives wrapped in quotes or split across lines.
    */
   private static boolean isWhitespace(char c) {
      return Character.isWhitespace(c) || c == '\u00A0' || c == '"' || c == '\'' || c == '`' || c == '\u200B';
   }

   private static boolean isBase64Char(char c) {
      return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '+' || c == '/' || c == '-' || c == '_';
   }
}