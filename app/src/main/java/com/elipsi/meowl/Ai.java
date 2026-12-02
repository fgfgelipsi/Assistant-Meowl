package com.elipsi.meowl;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Разные нейросети: Claude, ChatGPT, DeepSeek, Gemini, Grok, OpenRouter. */
public class Ai {

    public static class Provider {
        public final String id, name, url, model, keyUrl, keyHint;
        public final boolean anthropic, vision;

        Provider(String id, String name, boolean anthropic, String url, String model,
                 String keyUrl, String keyHint, boolean vision) {
            this.id = id; this.name = name; this.anthropic = anthropic; this.url = url;
            this.model = model; this.keyUrl = keyUrl; this.keyHint = keyHint; this.vision = vision;
        }
    }

    public static final Provider[] PROVIDERS = {
            new Provider("claude", "Claude", true, "https://api.anthropic.com/v1/messages",
                    "claude-opus-5-5", "https://console.anthropic.com/settings/keys", "sk-ant-...", true),
            new Provider("chatgpt", "ChatGPT", false, "https://api.openai.com/v1/chat/completions",
                    "chat-latest", "https://platform.openai.com/api-keys", "sk-...", true),
            new Provider("deepseek", "DeepSeek", false, "https://api.deepseek.com/chat/completions",
                    "deepseek-flash", "https://platform.deepseek.com/api_keys", "sk-...", false),
            new Provider("gemini", "Gemini", false,
                    "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
                    "gemini-3.8-flash", "https://aistudio.google.com/apikey", "AIza...", true),
            new Provider("grok", "Grok", false, "https://api.x.ai/v1/chat/completions",
                    "grok-4.7", "https://console.x.ai", "xai-...", true),
            new Provider("openrouter", "OpenRouter", false, "https://openrouter.ai/api/v1/chat/completions",
                    "openrouter/auto", "https://openrouter.ai/settings/keys", "sk-or-...", true),
    };

    /** Одно сообщение переписки. */
    public static class Msg {
        public final String role; // user / assistant
        public final String text;
        public final String image; // base64 jpeg или null

        public Msg(String role, String text, String image) {
            this.role = role; this.text = text; this.image = image;
        }
    }

    public static Provider get(String id) {
        for (Provider p : PROVIDERS) if (p.id.equals(id)) return p;
        return PROVIDERS[0];
    }

    public static Provider current(SharedPreferences prefs) {
        return get(prefs.getString("provider", "claude"));
    }

    public static String key(SharedPreferences prefs, Provider p) {
        String k = prefs.getString("key_" + p.id, "");
        if (k.isEmpty() && p.id.equals("claude")) k = prefs.getString("apiKey", ""); // старая версия
        return k.trim();
    }

    public static String model(SharedPreferences prefs, Provider p) {
        String m = prefs.getString("model_" + p.id, "").trim();
        if (m.isEmpty() && p.id.equals("claude")) m = prefs.getString("model", "").trim(); // старая версия
        return m.isEmpty() ? p.model : m;
    }

    /** Сюда прилетает ответ по кусочкам, пока он печатается. */
    public interface Listener {
        void onText(String soFar);
    }

    /** Отправить переписку и получить ответ (вызывать НЕ в главном потоке). */
    public static String ask(Provider p, String key, String model, String system, List<Msg> msgs,
                             boolean fast, Listener listener) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("stream", true);
        if (fast) {
            // быстрый режим: без долгих «размышлений»
            if (p.id.equals("deepseek")) body.put("thinking", new JSONObject().put("type", "disabled"));
            else if (p.id.equals("gemini") || p.id.equals("grok")) body.put("reasoning_effort", "low");
        }
        JSONArray arr = new JSONArray();
        if (p.anthropic) {
            body.put("max_tokens", 1500);
            body.put("system", system);
            for (Msg m : msgs) {
                JSONObject o = new JSONObject();
                o.put("role", m.role);
                if (m.image != null) {
                    JSONArray content = new JSONArray();
                    JSONObject src = new JSONObject();
                    src.put("type", "base64");
                    src.put("media_type", "image/jpeg");
                    src.put("data", m.image);
                    content.put(new JSONObject().put("type", "image").put("source", src));
                    content.put(new JSONObject().put("type", "text").put("text", m.text));
                    o.put("content", content);
                } else {
                    o.put("content", m.text);
                }
                arr.put(o);
            }
        } else {
            arr.put(new JSONObject().put("role", "system").put("content", system));
            for (Msg m : msgs) {
                JSONObject o = new JSONObject();
                o.put("role", m.role);
                if (m.image != null) {
                    JSONArray content = new JSONArray();
                    content.put(new JSONObject().put("type", "text").put("text", m.text));
                    JSONObject url = new JSONObject().put("url", "data:image/jpeg;base64," + m.image);
                    content.put(new JSONObject().put("type", "image_url").put("image_url", url));
                    o.put("content", content);
                } else {
                    o.put("content", m.text);
                }
                arr.put(o);
            }
        }
        body.put("messages", arr);

        HttpURLConnection c = (HttpURLConnection) new URL(p.url).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(180000);
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            if (p.anthropic) {
                c.setRequestProperty("x-api-key", key);
                c.setRequestProperty("anthropic-version", "2023-06-01");
            } else {
                c.setRequestProperty("Authorization", "Bearer " + key);
                if (p.id.equals("openrouter")) {
                    c.setRequestProperty("HTTP-Referer", "https://github.com/fgfgelipsi/Assistant-Meowl");
                    c.setRequestProperty("X-Title", "Assistant Meowl");
                }
            }
            byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) { os.write(out); }
            int code = c.getResponseCode();
            if (code >= 400) {
                String resp = readAll(c.getErrorStream());
                throw new Exception(friendlyError(p, code, errorMessage(resp)));
            }
            StringBuilder sb = new StringBuilder();
            long lastPush = 0;
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.startsWith("data:")) continue;
                String data = line.substring(5).trim();
                if (data.isEmpty()) continue;
                if (data.equals("[DONE]")) break;
                JSONObject j;
                try { j = new JSONObject(data); } catch (Exception e) { continue; }
                if (p.anthropic) {
                    String type = j.optString("type");
                    if (type.equals("content_block_delta")) {
                        JSONObject dl = j.optJSONObject("delta");
                        if (dl != null && "text_delta".equals(dl.optString("type"))) sb.append(dl.optString("text"));
                    } else if (type.equals("error")) {
                        JSONObject er = j.optJSONObject("error");
                        String msg = er == null ? "" : er.optString("message");
                        throw new Exception(friendlyError(p, 529, msg));
                    } else if (type.equals("message_stop")) {
                        break;
                    }
                } else {
                    if (j.has("error")) throw new Exception(friendlyError(p, 500, errorMessage(data)));
                    JSONArray ch = j.optJSONArray("choices");
                    if (ch == null || ch.length() == 0) continue;
                    JSONObject dl = ch.getJSONObject(0).optJSONObject("delta");
                    if (dl == null) continue;
                    Object content = dl.opt("content");
                    if (content instanceof String) sb.append((String) content);
                }
                long now = System.currentTimeMillis();
                if (listener != null && sb.length() > 0 && now - lastPush > 120) {
                    lastPush = now;
                    listener.onText(clean(sb.toString()));
                }
            }
            br.close();
            String text = clean(sb.toString());
            if (text.isEmpty()) throw new Exception("Нейросеть прислала пустой ответ, попробуй ещё раз");
            if (listener != null) listener.onText(text);
            return text;
        } catch (java.net.UnknownHostException e) {
            throw new Exception("Нет интернета");
        } catch (java.net.SocketTimeoutException e) {
            throw new Exception(p.name + " слишком долго думал, попробуй ещё раз");
        } finally {
            c.disconnect();
        }
    }

    private static String errorMessage(String resp) {
        try {
            Object e = new JSONObject(resp).opt("error");
            if (e instanceof JSONObject) return ((JSONObject) e).optString("message", "");
            if (e != null) return e.toString();
        } catch (Exception ignored) { }
        try {
            Object e = new JSONArray(resp).getJSONObject(0).getJSONObject("error").optString("message", "");
            return e.toString();
        } catch (Exception ignored) { }
        return resp.length() > 200 ? resp.substring(0, 200) : resp;
    }

    private static String friendlyError(Provider p, int code, String msg) {
        String m = msg == null ? "" : msg.toLowerCase();
        if (code == 401 || code == 403 && m.contains("key"))
            return "Неправильный API-ключ " + p.name + ". Проверь его в приложении.";
        if (m.contains("credit") || m.contains("balance") || m.contains("quota") || m.contains("billing")
                || code == 402)
            return "На ключе " + p.name + " закончились деньги или лимит. Пополни баланс или выбери другую нейросеть.";
        if (code == 429) return "Слишком много вопросов подряд, подожди минутку.";
        if (code >= 500) return p.name + " сейчас перегружен, попробуй ещё раз.";
        if (code == 404 || m.contains("model"))
            return "Модель не найдена. Проверь название модели в приложении. (" + msg + ")";
        return "Ошибка " + code + (msg.isEmpty() ? "" : ": " + msg);
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
        is.close();
        return bo.toString("UTF-8");
    }

    public static String clean(String t) {
        t = t.replace("**", "").replace("__", "").replace("`", "");
        t = t.replaceAll("(?m)^#{1,6}\\s*", "");
        return t.trim();
    }
}
