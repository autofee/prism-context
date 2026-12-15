package com.prism.core.store;

import com.prism.core.model.Fragments;
import com.prism.core.util.JsonCodec;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.ContextStore;
import com.prism.sdk.spi.SpaceRouter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** JSONL 存储：每行只序列化 payload。路径内嵌，同步读写。 */
public class JsonlStore implements ContextStore {

    private final String code;
    private final Path path;
    private final Consumer<ContextSpace> beforeLoad;

    public JsonlStore(String code, Path path, Consumer<ContextSpace> beforeLoad) {
        this.code = code;
        this.path = path;
        this.beforeLoad = beforeLoad == null ? space -> { } : beforeLoad;
    }

    public JsonlStore(String code, Path path) {
        this(code, path, null);
    }

    public JsonlStore(Path path) {
        this("jsonl", path, null);
    }

    @Override
    public String code() {
        return code;
    }

    public Path path() {
        return path;
    }

    @Override
    public synchronized void load(ContextSpace space) {
        beforeLoad.accept(space);
        if (!Files.exists(path)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).isBlank()) {
                    continue;
                }
                Object payload = JsonCodec.read(lines.get(i));
                SpaceFragment fragment = Fragments.of(
                        space.code(), "line-" + i, code, "JSON", payload);
                space.push(SpaceRouter.direct(), fragment);
            }
        } catch (IOException e) {
            throw new IllegalStateException("load jsonl failed: " + path, e);
        }
    }

    @Override
    public synchronized void flush(ContextSpace space) {
        RouterResult all = space.pull(SpaceRouter.all());
        StringBuilder out = new StringBuilder();
        for (SpaceFragment fragment : all.fragments()) {
            out.append(JsonCodec.write(fragment.payload())).append('\n');
        }
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("flush jsonl failed: " + path, e);
        }
    }
}
