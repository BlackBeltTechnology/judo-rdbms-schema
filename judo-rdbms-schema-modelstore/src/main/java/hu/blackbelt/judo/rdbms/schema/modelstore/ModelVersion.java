package hu.blackbelt.judo.rdbms.schema.modelstore;

import com.vdurmont.semver4j.Semver;
import lombok.*;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;

import static hu.blackbelt.judo.rdbms.schema.modelstore.SemverFactory.createSemver;

@Builder(builderMethodName = "buildVersion", toBuilder = true)
public final class ModelVersion {

    @Getter @NonNull
    private String modelName;

    @Getter @Builder.Default
    private Semver version =
            createSemver("1.0.0." + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()));

    @Getter @Builder.Default
    private Timestamp createTime = new Timestamp(new Date().getTime());

    @Getter @Singular("addEntry")
    private Collection<ModelEntry> entries;


    public ModelEntry getEntryByModelType(String modelType) {
        return entries.stream()
                .filter(e -> e.getModelType().equals(modelType))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("ModelType not found in version: " + modelType));
    }

    public static class ModelEntry {

        @Getter @Setter @NonNull
        private String modelType;

        @Getter @Builder.Default
        private long size = -1;

        @Getter @NonNull
        private InputStream data;

        @Builder(builderMethodName = "buildEntry", toBuilder = true)
        @SneakyThrows(IOException.class)
        private ModelEntry(String modelType, InputStream data, long size) {
            this.modelType = modelType;
            this.data = data;
            if (size == -1) {
                this.size = data.available();
            }
        }
    }

}
