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
