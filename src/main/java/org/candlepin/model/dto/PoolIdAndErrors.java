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
package org.candlepin.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * Pool
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.PROPERTY)
public class PoolIdAndErrors implements Serializable {
    @Serial
    private static final long serialVersionUID = 3991230823059230558L;

    private String poolId;
    private List<String> errors;

    public PoolIdAndErrors() {
    }

    public PoolIdAndErrors(String id, List<String> errors) {
        this.poolId = id;
        this.errors = errors;
    }

    public String getPoolId() {
        return poolId;
    }
    public void setPoolId(String id) {
        this.poolId = id;
    }
    public List<String> getErrors() {
        return errors;
    }
    public void setErrors(List<String> errors) {
        this.errors = errors;
    }

    @Override
    public String toString() {
        return "Pool " + poolId + " had " + errors.size() + " errors";
    }
}
