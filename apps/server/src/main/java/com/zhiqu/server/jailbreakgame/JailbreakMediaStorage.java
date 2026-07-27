package com.zhiqu.server.jailbreakgame;

import com.zhiqu.server.config.MediaProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Component
class JailbreakMediaStorage {
    private final Path root;

    JailbreakMediaStorage(MediaProperties properties) {
        root = Path.of(properties.root() == null || properties.root().isBlank() ? "./data/media" : properties.root()).toAbsolutePath().normalize();
    }

    String store(byte[] bytes, String extension) {
        try {
            Files.createDirectories(root);
            String safeExtension = extension != null && extension.matches("[a-z0-9]{1,8}") ? extension.toLowerCase(Locale.ROOT) : "bin";
            String key = UUID.randomUUID() + "." + safeExtension;
            Files.write(root.resolve(key), bytes);
            return key;
        } catch (IOException error) {
            throw new IllegalStateException("无法保存游戏语音", error);
        }
    }

    FileSystemResource load(String key) {
        Path file = safePath(key);
        if (!Files.isRegularFile(file)) throw new IllegalArgumentException("语音不存在");
        return new FileSystemResource(file);
    }

    void delete(String key) {
        try { Files.deleteIfExists(safePath(key)); } catch (IOException ignored) { }
    }

    private Path safePath(String key) {
        if (key == null || !key.matches("[0-9a-fA-F-]{36}\\.[a-z0-9]{1,8}")) throw new IllegalArgumentException("语音地址不正确");
        Path file = root.resolve(key).normalize();
        if (!file.startsWith(root)) throw new IllegalArgumentException("语音地址不正确");
        return file;
    }
}
