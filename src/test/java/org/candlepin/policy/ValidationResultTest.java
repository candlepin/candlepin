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
package org.candlepin.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ValidationResultTest
 */
class ValidationResultTest {
    private ValidationResult vr;

    @BeforeEach
    void init() {
        vr = new ValidationResult();
    }

    @Test
    void emptyErrors() {
        assertThat(vr.getErrors()).isNotNull();
        assertThat(vr.getErrors()).isEmpty();
    }

    @Test
    void addErrorsNull() {
        vr.addError((ValidationError) null);
        assertThat(vr.getErrors()).isNotEmpty();
        assertThat(vr.getErrors().get(0)).isNull();
    }

    @Test
    void addErrorString() {
        vr.addError("error1");
        assertThat(vr.getErrors()).isNotEmpty();
        assertThat(vr.getErrors()).isNotEmpty();
    }

    @Test
    void addError() {
        ValidationError ve = mock(ValidationError.class);
        vr.addError(ve);
        assertThat(vr.getErrors()).isNotEmpty();
        assertThat(vr.getErrors().get(0)).isEqualTo(ve);
    }

    @Test
    void emptyErrorKeys() {
        assertThat(vr.getErrorKeys()).isNotNull();
        assertThat(vr.getErrorKeys()).isEmpty();
    }

    @Test
    void addErrorKeyNull() {
        vr.addError((RulesValidationError) null);
        assertThat(vr.getErrorKeys()).isNotEmpty();
        assertThat(vr.getErrorKeys().get(0)).isNull();
    }

    @Test
    void addErrorKey() {
        RulesValidationError ve = mock(RulesValidationError.class);
        vr.addError(ve);
        assertThat(vr.getErrorKeys()).isNotEmpty();
        assertThat(vr.getErrorKeys().get(0)).isEqualTo(ve);
    }

    @Test
    void hasErrorKeys() {
        assertThat(vr.hasErrorKeys()).isFalse();
        vr.addError(mock(RulesValidationError.class));
        assertThat(vr.hasErrorKeys()).isTrue();
    }

    @Test
    void getWarnings() {
        assertThat(vr.getWarnings()).isEmpty();
    }

    @Test
    void addWarning() {
        ValidationWarning vw = mock(ValidationWarning.class);
        vr.addWarning(vw);
        assertThat(vr.getWarnings()).isNotEmpty();
        assertThat(vr.getWarnings().get(0)).isEqualTo(vw);
    }

    @Test
    void addWarningString() {
        vr.addWarning("warning");
        assertThat(vr.getWarnings()).isNotEmpty();
        assertThat(vr.getWarnings().get(0).getResourceKey()).isEqualTo("warning");
    }

    @Test
    void hasErrors() {
        assertThat(vr.hasErrors()).isFalse();
        vr.addError("error");
        assertThat(vr.hasErrors()).isTrue();
    }

    @Test
    void hasWarnings() {
        assertThat(vr.hasWarnings()).isFalse();
        vr.addWarning("warning");
        assertThat(vr.hasWarnings()).isTrue();
    }

    @Test
    void isSuccessful() {
        assertThat(vr.isSuccessful()).isTrue();
        vr.addError("unsuccessful");
        assertThat(vr.isSuccessful()).isFalse();
    }
}
