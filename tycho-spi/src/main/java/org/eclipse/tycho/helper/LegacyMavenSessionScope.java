/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which accompanies this distribution,
 * and is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.helper;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.LegacySupport;

/**
 * Bridges optional thread context and the session required by Maven's legacy consumers.
 */
@Named
@Singleton
public class LegacyMavenSessionScope {

    private final LegacySupport legacySupport;

    @Inject
    public LegacyMavenSessionScope(LegacySupport legacySupport) {
        this.legacySupport = legacySupport;
    }

    public MavenSession currentSession() {
        return legacySupport.getSession();
    }

    public Scope enter(MavenSession session) {
        MavenSession previous = legacySupport.getSession();
        boolean changed = previous != session;
        if (changed) {
            // Maven clears the inherited legacy reference even when setting the same session.
            legacySupport.setSession(session);
        }
        return new Scope(previous, changed);
    }

    public final class Scope implements AutoCloseable {
        private final MavenSession previous;
        private final boolean changed;

        private Scope(MavenSession previous, boolean changed) {
            this.previous = previous;
            this.changed = changed;
        }

        @Override
        public void close() {
            if (changed) {
                legacySupport.setSession(previous);
            }
        }
    }
}
