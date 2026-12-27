/*******************************************************************************
 * Copyright (c) 2026 Hannes Wellmann and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.helper;

import javax.inject.Provider;

import org.apache.maven.execution.MavenSession;

public class MavenSessionTool {

    private MavenSessionTool() {
    }

    /**
     * Returns the session of the current build, or {@code null} if called outside of a build (i.e.
     * outside of Maven's session scope), like {@code LegacySupport.getSession()} did.
     */
    public static MavenSession getSession(Provider<MavenSession> sessionProvider) {
        try {
            return sessionProvider.get();
        } catch (RuntimeException e) {
            // Outside of the session scope. Don't catch Guice types here, they are not visible to extension realms.
            return null;
        }
    }
}
