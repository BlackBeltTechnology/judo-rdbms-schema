package hu.blackbelt.judo.rdbms.schema.incremental;

import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;

import java.util.Map;

public interface ReviewCollector extends ReviewResolver {
    Map<String, String> getReviewScripts();
}
