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
package org.candlepin.controller.mode;

// import static org.hamcrest.MatcherAssert.*;
// import static org.hamcrest.Matchers.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.controller.mode.CandlepinModeManager.Mode;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Iterator;
import java.util.Set;


/**
 * Test suite for the CandlepinModeManager
 */
public class CandlepinModeManagerTest {

    public CandlepinModeManager buildModeManager() {
        return new CandlepinModeManager();
    }

    @Test
    void defaultsToNormalMode() {
        CandlepinModeManager manager = this.buildModeManager();

        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);
    }

    @Test
    void entersSuspendMode() {
        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations("reason_class-1", "test reason");

        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void resumesNormalMode() {
        String reasonClass = "reason_class-1";
        String reason = "test_reason";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass, reason);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReason(reasonClass, reason);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);
    }

    @Test
    void resumesMultipleReasonsOfOneClass() {
        String reasonClass = "reason_class-1";
        String reason1 = "test_reason-1";
        String reason2 = "test_reason-2";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.suspendOperations(reasonClass, reason2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReasonClass(reasonClass);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);
    }

    @Test
    void resolvingReasonDoesNotResumeWhenOtherReasonsRemain() {
        String reasonClass = "reason_class-1";
        String reason1 = "test_reason-1";
        String reason2 = "test_reason-2";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.suspendOperations(reasonClass, reason2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReason(reasonClass, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void resolvingReasonDoesNotResumeWhenOtherReasonClassesRemain() {
        String reasonClass1 = "reason_class-1";
        String reasonClass2 = "reason_class-2";
        String reason1 = "test_reason-1";
        String reason2 = "test_reason-2";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass1, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.suspendOperations(reasonClass2, reason2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReason(reasonClass1, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void resolvingReasonClassDoesNotResumeWhenOtherReasonsRemain() {
        String reasonClass1 = "reason_class-1";
        String reasonClass2 = "reason_class-2";
        String reason1 = "test_reason-1";
        String reason2 = "test_reason-2";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass1, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.suspendOperations(reasonClass2, reason2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReasonClass(reasonClass1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void resolvingAllReasonClassesResumesNormalMode() {
        String reasonClass1 = "reason_class-1";
        String reasonClass2 = "reason_class-2";
        String reason1 = "test_reason-1";
        String reason2 = "test_reason-2";

        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations(reasonClass1, reason1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.suspendOperations(reasonClass2, reason2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReasonClass(reasonClass1);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReasonClass(reasonClass2);
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);
    }

    @Test
    void resolvingInvalidReasonNoops() {
        CandlepinModeManager manager = this.buildModeManager();

        manager.resolveSuspendReason("some bad reason class", "some reason");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);

        manager.suspendOperations("reason_class", "reason");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReason("some bad reason class", "some reason");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void resolvingInvalidClassReasonNoops() {
        CandlepinModeManager manager = this.buildModeManager();

        manager.resolveSuspendReasonClass("some bad reason class");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.NORMAL);

        manager.suspendOperations("reason_class", "reason");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);

        manager.resolveSuspendReasonClass("some bad reason class");
        assertThat(manager.getCurrentMode()).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void listenersNotifiedOnSuspendTransition() {
        ModeChangeListener listener = mock(ModeChangeListener.class);

        ArgumentCaptor<CandlepinModeManager> mmCaptor = ArgumentCaptor.forClass(CandlepinModeManager.class);
        ArgumentCaptor<Mode> pmCaptor = ArgumentCaptor.forClass(Mode.class);
        ArgumentCaptor<Mode> cmCaptor = ArgumentCaptor.forClass(Mode.class);

        CandlepinModeManager manager = this.buildModeManager();
        manager.registerModeChangeListener(listener);

        manager.suspendOperations("reason_class-1", "reason-1");
        manager.suspendOperations("reason_class-1", "reason-2");
        manager.suspendOperations("reason_class-2", "reason-1");
        manager.suspendOperations("reason_class-2", "reason-2");

        verify(listener, times(1))
            .handleModeChange(mmCaptor.capture(), pmCaptor.capture(), cmCaptor.capture());

        CandlepinModeManager mmReceived = mmCaptor.getValue();
        Mode pmReceived = pmCaptor.getValue();
        Mode cmReceived = cmCaptor.getValue();

        assertThat(mmReceived).isSameAs(manager);
        assertThat(pmReceived).isEqualTo(Mode.NORMAL);
        assertThat(cmReceived).isEqualTo(Mode.SUSPEND);
    }

    @Test
    void listenersNotifiedOnNormalModeTransition() {
        ModeChangeListener listener = mock(ModeChangeListener.class);

        ArgumentCaptor<CandlepinModeManager> mmCaptor = ArgumentCaptor.forClass(CandlepinModeManager.class);
        ArgumentCaptor<Mode> pmCaptor = ArgumentCaptor.forClass(Mode.class);
        ArgumentCaptor<Mode> cmCaptor = ArgumentCaptor.forClass(Mode.class);

        CandlepinModeManager manager = this.buildModeManager();
        manager.registerModeChangeListener(listener);

        manager.suspendOperations("reason_class-1", "reason-1");
        manager.suspendOperations("reason_class-1", "reason-2");
        manager.suspendOperations("reason_class-2", "reason-1");
        manager.suspendOperations("reason_class-2", "reason-2");

        verify(listener, times(1)).handleModeChange(eq(manager), eq(Mode.NORMAL), eq(Mode.SUSPEND));
        reset(listener);

        manager.resolveSuspendReason("reason_class-1", "reason-1");
        manager.resolveSuspendReason("reason_class-1", "reason-2");
        manager.resolveSuspendReason("reason_class-2", "reason-1");
        manager.resolveSuspendReason("reason_class-2", "reason-2");

        verify(listener, times(1))
            .handleModeChange(mmCaptor.capture(), pmCaptor.capture(), cmCaptor.capture());

        CandlepinModeManager mmReceived = mmCaptor.getValue();
        Mode pmReceived = pmCaptor.getValue();
        Mode cmReceived = cmCaptor.getValue();

        assertThat(mmReceived).isSameAs(manager);
        assertThat(pmReceived).isEqualTo(Mode.SUSPEND);
        assertThat(cmReceived).isEqualTo(Mode.NORMAL);
    }

    @Test
    void listenersNotifiedOnNormalModeTransitionWithClassResolution() {
        ModeChangeListener listener = mock(ModeChangeListener.class);

        ArgumentCaptor<CandlepinModeManager> mmCaptor = ArgumentCaptor.forClass(CandlepinModeManager.class);
        ArgumentCaptor<Mode> pmCaptor = ArgumentCaptor.forClass(Mode.class);
        ArgumentCaptor<Mode> cmCaptor = ArgumentCaptor.forClass(Mode.class);

        CandlepinModeManager manager = this.buildModeManager();
        manager.registerModeChangeListener(listener);

        manager.suspendOperations("reason_class-1", "reason-1");
        manager.suspendOperations("reason_class-1", "reason-2");
        manager.suspendOperations("reason_class-2", "reason-1");
        manager.suspendOperations("reason_class-2", "reason-2");

        verify(listener, times(1)).handleModeChange(eq(manager), eq(Mode.NORMAL), eq(Mode.SUSPEND));
        reset(listener);

        manager.resolveSuspendReasonClass("reason_class-1");
        manager.resolveSuspendReasonClass("reason_class-2");

        verify(listener, times(1))
            .handleModeChange(mmCaptor.capture(), pmCaptor.capture(), cmCaptor.capture());

        CandlepinModeManager mmReceived = mmCaptor.getValue();
        Mode pmReceived = pmCaptor.getValue();
        Mode cmReceived = cmCaptor.getValue();

        assertThat(mmReceived).isSameAs(manager);
        assertThat(pmReceived).isEqualTo(Mode.SUSPEND);
        assertThat(cmReceived).isEqualTo(Mode.NORMAL);
    }

    @Test
    void combinedReasonSetIncludesAllClassesAndReasons() {
        CandlepinModeManager manager = this.buildModeManager();

        manager.suspendOperations("reason_class-1", "reason-1");
        manager.suspendOperations("reason_class-1", "reason-2");
        manager.suspendOperations("reason_class-2", "reason-1");
        manager.suspendOperations("reason_class-2", "reason-2");

        Set<ModeChangeReason> reasons = manager.getModeChangeReasons();

        assertThat(reasons).hasSize(4);

        for (int i = 1; i <= 2; ++i) {
            for (int j = 1; j <= 2; ++j) {
                Iterator<ModeChangeReason> iterator = reasons.iterator();
                while (iterator.hasNext()) {
                    ModeChangeReason reason = iterator.next();

                    if (reason.getReasonClass().equals("reason_class-" + i) &&
                        reason.getReason().equals("reason-" + j)) {

                        iterator.remove();
                        break;
                    }
                }
            }
        }

        assertThat(reasons).hasSize(0);
    }
}
