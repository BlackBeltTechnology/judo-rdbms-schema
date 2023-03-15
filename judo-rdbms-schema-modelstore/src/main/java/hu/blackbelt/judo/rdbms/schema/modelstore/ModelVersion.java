package hu.blackbelt.judo.rdbms.schema.modelstore;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Store
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 * 
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 * 
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import lombok.*;
import org.osgi.framework.Version;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Date;

@Builder(builderMethodName = "buildVersion", toBuilder = true)
public final class ModelVersion {

    @Getter @NonNull
    private String modelName;

    @Getter @Builder.Default
    private Version version =
            new Version("1.0.0." + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()));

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
