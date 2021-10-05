package hu.blackbelt.judo.rdbms.schema.incremental;

import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;

import java.util.HashMap;
import java.util.Map;

public class ReviewResolverAndCollector implements ReviewCollector, ReviewResolver {
    Map<String, String> collectedReviews = new HashMap<>();
    ReviewResolver reviewResolver;

    public ReviewResolverAndCollector(ReviewResolver resolver) {
        this.reviewResolver = resolver;
    }

    @Override
    public Map<String, String> getReviewScripts() {
        return collectedReviews;
    }


    @Override
    public boolean exists(String s) {
        return reviewResolver.exists(s);
    }

    public String resolve(String name) {
        String ret = reviewResolver.resolve(name);
        collectedReviews.put(name, ret);
        return ret;
    }
}
