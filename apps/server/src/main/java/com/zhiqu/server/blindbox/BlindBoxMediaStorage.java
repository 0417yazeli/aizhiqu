package com.zhiqu.server.blindbox;

import com.zhiqu.server.config.MediaProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Component
class BlindBoxMediaStorage {
    private final Path root;

    BlindBoxMediaStorage(MediaProperties properties) {
        this.root = Path.of(properties.root() == null || properties.root().isBlank() ? "./data/media" : properties.root()).toAbsolutePath().normalize();
    }

    String store(byte[] bytes, String extension) {
        try {
            Files.createDirectories(root);
            String safeExtension = extension == null || !extension.matches("[a-z0-9]{1,8}") ? "bin" : extension.toLowerCase(Locale.ROOT);
            String key = UUID.randomUUID() + "." + safeExtension;
            Files.write(root.resolve(key), bytes);
            return key;
        } catch (IOException exception) {
            throw new IllegalStateException("无法保存游戏媒体", exception);
        }
    }

    FileSystemResource load(String key) {
        if (key == null || !key.matches("[0-9a-fA-F-]{36}\\.[a-z0-9]{1,8}")) throw new IllegalArgumentException("媒体地址不正确");
        Path file = root.resolve(key).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) throw new IllegalArgumentException("媒体不存在");
        return new FileSystemResource(file);
    }
}
