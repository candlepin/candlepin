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

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * Pool
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.PROPERTY)
public class PoolIdAndQuantity implements Serializable {
    @Serial
    private static final long serialVersionUID = 2968171615393788401L;

    private String poolId;
    private Integer quantity;

    public PoolIdAndQuantity() {
    }

    public PoolIdAndQuantity(String id, Integer quantity) {
        this.poolId = id;
        this.quantity = quantity;
    }

    public String getPoolId() {
        return poolId;
    }
    public void setPoolId(String id) {
        this.poolId = id;
    }
    public Integer getQuantity() {
        return quantity;
    }
    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
    public void addQuantity(Integer quantity) {
        this.quantity += quantity;
    }

    @Override
    public String toString() {
        return "Pool " + poolId + " with quantity " + quantity;
    }
}
