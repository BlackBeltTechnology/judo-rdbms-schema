package hu.blackbelt.judo.rdbms.schema.incremental;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.SaveArguments.rdbmsSaveArgumentsBuilder;

@Slf4j
public class RdbmsModelStreamProvider {

    public static InputStream getStreamsFromRdbmsModel(RdbmsModel rdbmsModelModel) {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        try {
            rdbmsModelModel.saveRdbmsModel(rdbmsSaveArgumentsBuilder()
                    .outputStream(byteArrayOutputStream).build());
            return new ByteArrayInputStream(byteArrayOutputStream.toByteArray());
        } catch (RdbmsModel.RdbmsValidationException | IOException e) {
            log.error("RDBMS error", e);
        }
        return null;
    }
}
