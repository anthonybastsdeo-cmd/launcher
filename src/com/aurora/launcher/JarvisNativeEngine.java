package com.aurora.launcher;

import android.content.Context;
import android.os.Environment;
import android.content.SharedPreferences;
import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.URL;
import java.util.UUID;

/** Owns the bundled llama.cpp process, which is loaded only on demand. */
final class JarvisNativeEngine {
    private final Context context;
    private Process process;
    private JarvisQwenModel loadedModel;
    private int port;
    private String key;
    private volatile boolean disposed;

    JarvisNativeEngine(Context context) { this.context = context.getApplicationContext(); }

    static File modelFile(Context context, JarvisQwenModel selection) {
        File directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return directory == null ? null : new File(directory, selection.fileName);
    }

    synchronized URL start(JarvisQwenModel selection) throws Exception {
        if (disposed) throw new IOException("Sessão encerrada.");
        if (process != null && process.isAlive() && loadedModel == selection) return endpoint();
        stop();
        SharedPreferences prefs = context.getSharedPreferences("jarvis_models", Context.MODE_PRIVATE);
        long id = prefs.getLong(selection.idKey(), -1);
        if (id < 0 || prefs.getLong(selection.checkedKey(), -2) != id || prefs.getInt(selection.resultKey(), 0) != 1)
            throw new JarvisApi.ApiError("Em Cérebro, baixe o modelo selecionado e aguarde a verificação do modelo.");
        File model = modelFile(context, selection);
        if (model == null || !model.canRead() || model.length() != selection.size) {
            model = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), selection.fileName);
        }
        if (!model.canRead() || model.length() != selection.size) {
            model = modelFile(context, selection);
            if (model == null) throw new JarvisApi.ApiError("Armazenamento indisponível.");
            File temporary = new File(model.getParentFile(), model.getName() + ".part");
            try {
                android.app.DownloadManager manager = context.getSystemService(android.app.DownloadManager.class);
                try (java.io.InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(id));
                     java.io.OutputStream out = new java.io.FileOutputStream(temporary)) {
                    byte[] buffer = new byte[256 * 1024];
                    int n;
                    long size = 0;
                    while ((n = in.read(buffer)) != -1) {
                        if (disposed || Thread.currentThread().isInterrupted()) throw new InterruptedException();
                        size += n;
                        if (size > selection.size) throw new IOException("Arquivo inválido");
                        out.write(buffer, 0, n);
                    }
                    if (size != selection.size) throw new IOException("Arquivo incompleto");
                }
                if (!temporary.renameTo(model)) throw new IOException("Falha ao salvar");
            } catch (IOException error) {
                throw new JarvisApi.ApiError("Não foi possível preparar o modelo anterior. Confira o espaço livre.");
            } finally { temporary.delete(); }
        }
        File libraries = new File(context.getApplicationInfo().nativeLibraryDir);
        File executable = new File(libraries, "libaura_llama_server.so");
        if (!executable.canExecute()) throw new JarvisApi.ApiError("Motor ARM64 incompatível com este aparelho.");
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            port = socket.getLocalPort();
        }
        key = UUID.randomUUID().toString();
        File log = new File("/dev/null");
        ProcessBuilder builder = new ProcessBuilder(executable.getAbsolutePath(), "-m", model.getAbsolutePath(),
                "--host", "127.0.0.1", "--port", String.valueOf(port), "--api-key", key,
                "-c", "2048", "-t", "3", "-np", "1", "-ngl", "0", "--no-webui");
        builder.directory(libraries);
        builder.environment().put("LD_LIBRARY_PATH", libraries.getAbsolutePath());
        builder.redirectErrorStream(true);
        builder.redirectOutput(log);
        process = builder.start();
        loadedModel = selection;
        try {
            for (int n = 0; n < 240; n++) {
                if (disposed || Thread.currentThread().isInterrupted()) throw new InterruptedException();
                if (!process.isAlive()) throw new JarvisApi.ApiError("O motor local não conseguiu carregar o modelo selecionado. Confira a memória disponível.");
                HttpURLConnection request = null;
                try {
                    request = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/health").openConnection(Proxy.NO_PROXY);
                    request.setConnectTimeout(500);
                    request.setReadTimeout(500);
                    request.setInstanceFollowRedirects(false);
                    request.setRequestProperty("Authorization", "Bearer " + key);
                    if (request.getResponseCode() == 200) return endpoint();
                } catch (IOException ignored) {
                } finally {
                    if (request != null) request.disconnect();
                }
                Thread.sleep(500);
            }
            throw new JarvisApi.ApiError("O modelo local demorou para carregar. Tente novamente.");
        } catch (Exception failure) {
            stop();
            throw failure;
        }
    }

    private URL endpoint() throws Exception { return new URL("http://127.0.0.1:" + port + "/v1/chat/completions"); }
    synchronized String authorization() { return key; }
    synchronized void stop() {
        if (process != null) {
            process.destroy();
            process.destroyForcibly();
            process = null;
            loadedModel = null;
        }
    }
    void close() {
        disposed = true;
        new Thread(this::stop, "jarvis-engine-stop").start();
    }
}
