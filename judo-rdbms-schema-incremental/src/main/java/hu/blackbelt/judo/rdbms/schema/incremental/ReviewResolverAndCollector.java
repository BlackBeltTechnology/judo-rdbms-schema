package hu.blackbelt.judo.rdbms.schema.incremental;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Incremental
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
