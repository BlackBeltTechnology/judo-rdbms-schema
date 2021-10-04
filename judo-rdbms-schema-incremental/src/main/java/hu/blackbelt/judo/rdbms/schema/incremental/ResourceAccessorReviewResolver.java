package hu.blackbelt.judo.rdbms.schema.incremental;

import com.google.common.io.CharStreams;
import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;
import liquibase.resource.ResourceAccessor;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;

public class ResourceAccessorReviewResolver implements ReviewResolver {
    ResourceAccessor resourceAccessor;

    public ResourceAccessorReviewResolver(ResourceAccessor resourceAccessor) {
        this.resourceAccessor = resourceAccessor;
    }

    @Override
    public boolean exists(String s) {
        try {
            return resourceAccessor.openStream(null, s) != null;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String resolve(String s) {
        String text = null;

        try (InputStream inputStream = resourceAccessor.openStream(null, s)) {
            try (final Reader reader = new InputStreamReader(inputStream)) {
                text = CharStreams.toString(reader);
            } catch (IOException e) {
            }
        } catch (IOException e) {
        }
        return text;
    }
}
