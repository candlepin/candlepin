/*
 * Copyright (c) 2009 - 2023 Red Hat, Inc.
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
package org.candlepin.policy.js;

import java.io.Serial;

/**
 * Exception thrown when we encounter an actual error executing a rule.
 */
public class RuleExecutionException extends RuntimeException {

    /**
     *
     */
    @Serial
    private static final long serialVersionUID = 7626131853403073043L;

    /**
     * ctor
     * @param t Actual cause of the error.
     */
    public RuleExecutionException(Throwable t) {
        super(t);
    }

    /**
     * ctor
     * @param msg Exception message
     */
    public RuleExecutionException(String msg) {
        super(msg);
    }

}
