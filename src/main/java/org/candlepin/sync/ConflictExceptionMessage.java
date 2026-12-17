/*
 * Copyright (c) 2009 - 2026 Red Hat, Inc.
 *
 * This software is licensed to you under the GNU General Public License,
 * version 2 (GPLv2). There is NO WARRANTY for this software, express or
 * implied, including the implied warranties of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. You should have received a copy of GPLv2
 * along with this software; if not, see
 * http://www.gnu.org/licenses/old-licenses/gpl-2.0.txt.
 *
 * Red Hat trademarks are not licensed under GPLv2. No permission is
 * granted to use or replicate Red Hat trademarks that are incorporated
 * in this software or its documentation.
 */
package org.candlepin.sync;

import org.candlepin.exceptions.ExceptionMessage;

import java.util.HashSet;
import java.util.Set;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * ConflictExceptionMessage: Used to serialize exception message plus a list of
 * import conflict keys.
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.FIELD)
public class ConflictExceptionMessage extends ExceptionMessage {

    private Set<ImportController.Conflict> conflicts;

    public ConflictExceptionMessage(String displayMessage,
        Set<ImportController.Conflict> conflicts) {
        super(displayMessage);
        this.conflicts = conflicts;
    }

    public ConflictExceptionMessage(String displayMessage,
        ImportController.Conflict conflict) {
        super(displayMessage);
        this.conflicts = new HashSet<>();
        this.conflicts.add(conflict);
    }

    public ConflictExceptionMessage() {
        super("");
        this.conflicts = new HashSet<>();
    }

    public Set<ImportController.Conflict> getConflicts() {
        return this.conflicts;
    }
}
