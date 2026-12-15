package com.prism.core.store;

import com.prism.core.model.Fragments;
import com.prism.sdk.model.RouterResult;
import com.prism.sdk.model.SpaceFragment;
import com.prism.sdk.spi.ContextSpace;
import com.prism.sdk.spi.ContextStore;
import com.prism.sdk.spi.SpaceRouter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** CSV 存储：每行 dataId,tag,payload，payload 为字符串。路径内嵌，同步读写。 */
public class CsvStore implements ContextStore {

    private final String code;
    private final Path path;
    private final Consumer<ContextSpace> beforeLoad;

    public CsvStore(String code, Path path, Consumer<ContextSpace> beforeLoad) {
        this.code = code;
        this.path = path;
        this.beforeLoad = beforeLoad == null ? space -> { } : beforeLoad;
    }

    public CsvStore(String code, Path path) {
        this(code, path, null);
    }

    public CsvStore(Path path) {
        this("csv", path, null);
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
            for (String line : lines) {
                if (line.isBlank()) {
                    continue;
                }
                List<String> cols = parseLine(line);
                String dataId = cols.size() > 0 ? cols.get(0) : "";
                String tag = cols.size() > 1 ? cols.get(1) : "ROW";
                String payload = cols.size() > 2 ? cols.get(2) : "";
                SpaceFragment fragment = Fragments.of(
                        space.code(), dataId, code, tag, payload);
                space.push(SpaceRouter.direct(), fragment);
            }
        } catch (IOException e) {
            throw new IllegalStateException("load csv failed: " + path, e);
        }
    }

    @Override
    public synchronized void flush(ContextSpace space) {
        RouterResult all = space.pull(SpaceRouter.all());
        StringBuilder out = new StringBuilder();
        for (SpaceFragment fragment : all.fragments()) {
            out.append(encode(fragment.meta().dataId())).append(',')
                    .append(encode(fragment.meta().tag())).append(',')
                    .append(encode(String.valueOf(fragment.payload()))).append('\n');
        }
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("flush csv failed: " + path, e);
        }
    }

    private static String encode(String value) {
        String v = value == null ? "" : value;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static List<String> parseLine(String line) {
        List<String> cols = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cols.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cols.add(current.toString());
        return cols;
    }
}
