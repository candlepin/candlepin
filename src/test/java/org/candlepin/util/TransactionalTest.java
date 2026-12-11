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
package org.candlepin.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.candlepin.util.Transactional.State;
import org.candlepin.util.function.CheckedRunnable;
import org.candlepin.util.function.CheckedSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.function.Supplier;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.transaction.Status;


/**
 * Test suite for the Transactional object
 */
@Execution(ExecutionMode.CONCURRENT)
class TransactionalTest  {

    /**
     * Test class that lets us control transaction state for testing various scenarios
     */
    public static class TestTransaction implements EntityTransaction {

        private boolean active;
        private boolean rollbackOnly;
        private int lastStatus;
        private Integer timeout;

        @Override
        public void begin() {
            this.active = true;
        }

        @Override
        public void commit() {
            if (!this.active) {
                throw new IllegalStateException();
            }

            this.active = false;
            this.lastStatus = Status.STATUS_COMMITTED;
        }

        @Override
        public boolean getRollbackOnly() {
            return this.rollbackOnly;
        }

        @Override
        public boolean isActive() {
            return this.active;
        }

        @Override
        public void rollback() {
            if (!this.active) {
                throw new IllegalStateException();
            }

            this.active = false;
            this.lastStatus = Status.STATUS_ROLLEDBACK;
        }

        @Override
        public void setRollbackOnly() {
            this.rollbackOnly = true;
        }

        public int getLastStatus() {
            return this.lastStatus;
        }

        @Override
        public void setTimeout(Integer timeout) {
            this.timeout = timeout;
        }

        @Override
        public Integer getTimeout() {
            return this.timeout;
        }
    }

    private EntityManager entityManager;
    private EntityTransaction transaction;

    @BeforeEach
    protected void init() {
        this.entityManager = mock(EntityManager.class);
        this.transaction = spy(new TestTransaction());

        doReturn(this.transaction).when(this.entityManager).getTransaction();
    }

    private Transactional buildTransactional() {
        return new Transactional(this.entityManager);
    }

    @Test
    void setCommitListener() {
        Transactional transactional = this.buildTransactional();

        transactional.onCommit(status -> { });
    }

    @Test
    void setMultipleCommitListeners() {
        Transactional transactional = this.buildTransactional();

        transactional.onCommit(status -> { });
        transactional.onCommit(status -> { });
    }

    @Test
    void setSameCommitListenerRepeatedly() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = status -> { };

        transactional.onCommit(listener);
        transactional.onCommit(listener);
    }

    @Test
    void cannotSetNullCommitListener() {
        Transactional transactional = this.buildTransactional();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> transactional.onCommit(null));
    }

    @Test
    void cannotSetCommitListenerInNonExclusiveMode() {
        Transactional.Listener listener = status -> { };
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.onCommit(listener));
    }

    @Test
    void setRollbackListener() {
        Transactional transactional = this.buildTransactional();

        transactional.onRollback(status -> { });
    }

    @Test
    void setMultipleRollbackListeners() {
        Transactional transactional = this.buildTransactional();

        transactional.onRollback(status -> { });
        transactional.onRollback(status -> { });
    }

    @Test
    void setSameRollbackListenerRepeatedly() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = status -> { };

        transactional.onRollback(listener);
        transactional.onRollback(listener);
    }

    @Test
    void cannotSetNullRollbackListener() {
        Transactional transactional = this.buildTransactional();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> transactional.onRollback(null));
    }

    @Test
    void cannotSetRollbackListenerInNonExclusiveMode() {
        Transactional.Listener listener = status -> { };
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.onRollback(listener));
    }

    @Test
    void setOnCompleteListener() {
        Transactional transactional = this.buildTransactional();

        transactional.onComplete(status -> { });
    }

    @Test
    void setMultipleOnCompleteListeners() {
        Transactional transactional = this.buildTransactional();

        transactional.onComplete(status -> { });
        transactional.onComplete(status -> { });
    }

    @Test
    void setSameOnCompleteListenerRepeatedly() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = status -> { };

        transactional.onComplete(listener);
        transactional.onComplete(listener);
    }

    @Test
    void cannotSetNullCompleteListener() {
        Transactional transactional = this.buildTransactional();
        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> transactional.onComplete(null));
    }

    @Test
    void executeWithRunnable() throws Exception {
        Transactional transactional = this.buildTransactional();
        Runnable task = mock(Runnable.class);

        transactional.execute(task);

        verify(task, times(1)).run();
    }

    @Test
    void executeWithCheckedRunnable() throws Exception {
        Transactional transactional = this.buildTransactional();
        CheckedRunnable task = mock(CheckedRunnable.class);

        transactional.checkedExecute(task);

        verify(task, times(1)).run();
    }

    @Test
    void executeWithSupplier() throws Exception {
        Transactional transactional = this.buildTransactional();

        String expected = "output";
        Supplier<String> task = mock(Supplier.class);
        doReturn(expected).when(task).get();

        String output = transactional.execute(task);

        verify(task, times(1)).get();
        assertThat(output).isEqualTo(expected);
    }

    @Test
    void executeWithCheckedSupplier() throws Exception {
        Transactional transactional = this.buildTransactional();

        String expected = "output";
        CheckedSupplier<String, RuntimeException> task = mock(CheckedSupplier.class);
        doReturn(expected).when(task).get();

        String output = transactional.checkedExecute(task);

        verify(task, times(1)).get();
        assertThat(output).isEqualTo(expected);
    }

    @Test
    void executionOfRunnableFailsOnActiveTransaction() {
        Transactional transactional = this.buildTransactional();

        this.transaction.begin();

        Runnable task = () -> { };
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void executionOfSupplierFailsOnActiveTransaction() {
        Transactional transactional = this.buildTransactional();

        this.transaction.begin();

        Supplier task = () -> "generated_output";
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void executionOfCheckedRunnableFailsOnActiveTransaction() {
        Transactional transactional = this.buildTransactional();

        this.transaction.begin();

        CheckedRunnable task = () -> { };
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void executionOfCheckedSupplierFailsOnActiveTransaction() {
        Transactional transactional = this.buildTransactional();

        this.transaction.begin();

        CheckedSupplier task = () -> "generated_output";
        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void executionOfRunnableCanUseActiveTransactions() {
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        this.transaction.begin();
        reset(this.transaction);

        Runnable task = () -> { };

        transactional.execute(task);

        verify(this.transaction, never()).begin();
        verify(this.transaction, never()).commit();
    }

    @Test
    void executionOfSupplierCanUseActiveTransactions() {
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        this.transaction.begin();
        reset(this.transaction);

        String expected = "generated_output";
        Supplier<String> task = () -> expected;

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(this.transaction, never()).begin();
        verify(this.transaction, never()).commit();
    }

    @Test
    void executionOfCheckedRunnableCanUseActiveTransactions() {
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        this.transaction.begin();
        reset(this.transaction);

        CheckedRunnable<RuntimeException> task = () -> { };

        transactional.checkedExecute(task);

        verify(this.transaction, never()).begin();
        verify(this.transaction, never()).commit();
    }

    @Test
    void executionOfCheckedSupplierCanUseActiveTransactions() {
        Transactional transactional = this.buildTransactional()
            .allowExistingTransactions();

        this.transaction.begin();
        reset(this.transaction);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> expected;

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(this.transaction, never()).begin();
        verify(this.transaction, never()).commit();
    }

    @Test
    void rollbackOnUncaughtRunnableException() throws Exception {
        Transactional transactional = this.buildTransactional();
        Runnable task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).rollback();
    }

    @Test
    void rollbackOnUncaughtSupplierException() throws Exception {
        Transactional transactional = this.buildTransactional();
        Supplier task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).rollback();
    }

    @Test
    void rollbackOnCheckedRunnableException() throws Exception {
        Transactional transactional = this.buildTransactional();
        CheckedRunnable task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).rollback();
    }

    @Test
    void rollbackOnCheckedSupplierException() throws Exception {
        Transactional transactional = this.buildTransactional();
        CheckedSupplier task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).rollback();
    }

    @Test
    void commitOnUncaughtRunnableExceptionWithCommitOnException() throws Exception {
        Transactional transactional = this.buildTransactional()
            .commitOnException();

        Runnable task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).commit();
    }

    @Test
    void commitOnUncaughtSupplierExceptionWithCommitOnException() throws Exception {
        Transactional transactional = this.buildTransactional()
            .commitOnException();

        Supplier task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).commit();
    }

    @Test
    void commitOnCheckedRunnableExceptionWithCommitOnException() throws Exception {
        Transactional transactional = this.buildTransactional()
            .commitOnException();

        CheckedRunnable task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).commit();
    }

    @Test
    void commitOnCheckedSupplierExceptionWithCommitOnException() throws Exception {
        Transactional transactional = this.buildTransactional()
            .commitOnException();

        CheckedSupplier task = () -> { throw new SecurityException("kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(this.transaction, times(1)).begin();
        verify(this.transaction, times(1)).commit();
    }

    @Test
    void executeRunsCommitListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener);

        Runnable task = () -> { };
        transactional.execute(task);

        verify(listener, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsCommitListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener);

        String expected = "generated_output";
        Supplier<String> task = () -> expected;

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsCommitListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener);

        CheckedRunnable task = () -> { };
        transactional.checkedExecute(task);

        verify(listener, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsCommitListenersAfterExecutionOfCheckedSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> expected;

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsMultipleCommitListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener1)
            .onCommit(listener2);

        Runnable task = () -> { };
        transactional.execute(task);

        verify(listener1, times(1)).transactionComplete(State.COMMITTED);
        verify(listener2, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsMultipleCommitListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener1)
            .onCommit(listener2);

        String expected = "generated_output";
        Supplier<String> task = () -> expected;

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener1, times(1)).transactionComplete(State.COMMITTED);
        verify(listener2, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsMultipleCommitListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener1)
            .onCommit(listener2);

        CheckedRunnable<RuntimeException> task = () -> { };

        transactional.checkedExecute(task);

        verify(listener1, times(1)).transactionComplete(State.COMMITTED);
        verify(listener2, times(1)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsMultipleCommitListenersAfterExecutionOfCheckedSupplier() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener1)
            .onCommit(listener2);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> expected;

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener1, times(1)).transactionComplete(State.COMMITTED);
        verify(listener2, times(1)).transactionComplete(State.COMMITTED);
    }


    @Test
    void executeRunsIdenticalCommitListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener)
            .onCommit(listener);

        Runnable task = () -> { };
        transactional.execute(task);

        verify(listener, times(2)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsIdenticalCommitListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener)
            .onCommit(listener);

        String expected = "generated_output";
        Supplier<String> task = () -> expected;

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(2)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsIdenticalCommitListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener)
            .onCommit(listener);

        CheckedRunnable<RuntimeException> task = () -> { };

        transactional.checkedExecute(task);

        verify(listener, times(2)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsIdenticalCommitListenersAfterExecutionOfCheckedSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onCommit(listener)
            .onCommit(listener);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> expected;

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);

        verify(listener, times(2)).transactionComplete(State.COMMITTED);
    }

    @Test
    void executeRunsRollbackListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener);

        Runnable task = () -> { this.transaction.setRollbackOnly(); };
        transactional.execute(task);

        verify(listener, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener);

        String expected = "generated_output";
        Supplier<String> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener);

        CheckedRunnable<RuntimeException> task = () -> { this.transaction.setRollbackOnly(); };

        transactional.checkedExecute(task);

        verify(listener, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExecutionOfCheckedSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsMultipleRollbackListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener1)
            .onRollback(listener2);

        Runnable task = () -> { this.transaction.setRollbackOnly(); };
        transactional.execute(task);

        verify(listener1, times(1)).transactionComplete(State.ROLLED_BACK);
        verify(listener2, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsMultipleRollbackListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener1)
            .onRollback(listener2);

        String expected = "generated_output";
        Supplier<String> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.execute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener1, times(1)).transactionComplete(State.ROLLED_BACK);
        verify(listener2, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsMultipleRollbackListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener1)
            .onRollback(listener2);

        CheckedRunnable<RuntimeException> task = () -> { this.transaction.setRollbackOnly(); };

        transactional.checkedExecute(task);

        verify(listener1, times(1)).transactionComplete(State.ROLLED_BACK);
        verify(listener2, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsMultipleRollbackListenersAfterExecutionOfCheckedSupplier() {
        Transactional.Listener listener1 = mock(Transactional.Listener.class);
        Transactional.Listener listener2 = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener1)
            .onRollback(listener2);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener1, times(1)).transactionComplete(State.ROLLED_BACK);
        verify(listener2, times(1)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsIdenticalRollbackListenersAfterExecutionOfRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener)
            .onRollback(listener);

        Runnable task = () -> {
            this.transaction.setRollbackOnly();
        };

        transactional.execute(task);

        verify(listener, times(2)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsIdenticalRollbackListenersAfterExecutionOfSupplier() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener)
            .onRollback(listener);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(2)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsIdenticalRollbackListenersAfterExecutionOfCheckedRunnable() {
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener)
            .onRollback(listener);

        CheckedRunnable<RuntimeException> task = () -> {
            this.transaction.setRollbackOnly();
        };

        transactional.checkedExecute(task);

        verify(listener, times(2)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsIdenticalRollbackListenersAfterExecutionOfCheckedSupplier() {

        Transactional.Listener listener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .onRollback(listener)
            .onRollback(listener);

        String expected = "generated_output";
        CheckedSupplier<String, RuntimeException> task = () -> {
            this.transaction.setRollbackOnly();
            return expected;
        };

        String output = transactional.checkedExecute(task);

        assertThat(output).isEqualTo(expected);
        verify(listener, times(2)).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void exceptionWhenTransactionCommittedDuringExclusiveExecutionOfRunnable() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Runnable task = () -> { this.transaction.rollback(); };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void exceptionWhenTransactionCommittedDuringExclusiveExecutionOfSupplier() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Supplier task = () -> {
            this.transaction.rollback();
            return "output";
        };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void exceptionWhenTransactionCommittedDuringExclusiveExecutionOfCheckedRunnable() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        CheckedRunnable task = () -> { this.transaction.rollback(); };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void exceptionWhenTransactionCommittedDuringExclusiveExecutionOfCheckedSupplier() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        CheckedSupplier task = () -> {
            this.transaction.rollback();
            return "output";
        };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void exceptionWhenTransactionRolledBackDuringExclusiveExecutionOfRunnable() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Runnable task = () -> { this.transaction.rollback(); };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void exceptionWhenTransactionRolledBackDuringExclusiveExecutionOfSupplier() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        Supplier task = () -> {
            this.transaction.rollback();
            return "output";
        };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.execute(task));
    }

    @Test
    void exceptionWhenTransactionRolledBackDuringExclusiveExecutionOfCheckedRunnable() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        CheckedRunnable task = () -> { this.transaction.rollback(); };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void exceptionWhenTransactionRolledBackDuringExclusiveExecutionOfCheckedSupplier() {
        Transactional transactional = this.buildTransactional();
        Transactional.Listener listener = mock(Transactional.Listener.class);

        CheckedSupplier task = () -> {
            this.transaction.rollback();
            return "output";
        };

        assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void executeRunsCommitListenersAfterExceptionInRunnableWithCommitOnException() {
        Transactional.Listener commitListener = mock(Transactional.Listener.class);
        Transactional.Listener rollbackListener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .commitOnException()
            .onCommit(commitListener)
            .onRollback(rollbackListener);

        Runnable task = () -> { throw new SecurityException("Kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(commitListener, times(1)).transactionComplete(State.COMMITTED);
        verify(rollbackListener, never()).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExceptionInSupplierWithCommitOnException() {
        Transactional.Listener commitListener = mock(Transactional.Listener.class);
        Transactional.Listener rollbackListener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .commitOnException()
            .onCommit(commitListener)
            .onRollback(rollbackListener);

        Supplier<String> task = () -> { throw new SecurityException("Kaboom"); };

        assertThatExceptionOfType(TransactionExecutionException.class).isThrownBy(() -> transactional.execute(task));

        verify(commitListener, times(1)).transactionComplete(State.COMMITTED);
        verify(rollbackListener, never()).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExceptionInCheckedRunnableWithCommitOnException() {
        Transactional.Listener commitListener = mock(Transactional.Listener.class);
        Transactional.Listener rollbackListener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .commitOnException()
            .onCommit(commitListener)
            .onRollback(rollbackListener);

        CheckedRunnable<RuntimeException> task = () -> { throw new SecurityException("Kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(commitListener, times(1)).transactionComplete(State.COMMITTED);
        verify(rollbackListener, never()).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void executeRunsRollbackListenersAfterExceptionInCheckedSupplierWithCommitOnException() {
        Transactional.Listener commitListener = mock(Transactional.Listener.class);
        Transactional.Listener rollbackListener = mock(Transactional.Listener.class);

        Transactional transactional = this.buildTransactional()
            .commitOnException()
            .onCommit(commitListener)
            .onRollback(rollbackListener);

        CheckedSupplier<String, RuntimeException> task = () -> { throw new SecurityException("Kaboom"); };

        assertThatExceptionOfType(SecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));

        verify(commitListener, times(1)).transactionComplete(State.COMMITTED);
        verify(rollbackListener, never()).transactionComplete(State.ROLLED_BACK);
    }

    @Test
    void runtimeExceptionsInCheckedRunnableDoNotTriggerCastClassException() {
        Transactional transactional = this.buildTransactional();

        CheckedRunnable<GeneralSecurityException> task = () -> {
            int val = Integer.parseInt("hello");
            throw new GeneralSecurityException("uh oh!");
        };

        assertThatExceptionOfType(NumberFormatException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void runtimeExceptionsInCheckedSupplierDoNotTriggerCastClassException() {
        Transactional transactional = this.buildTransactional();

        CheckedSupplier<String, GeneralSecurityException> task = () -> {
            int val = Integer.parseInt("hello");
            throw new GeneralSecurityException("uh oh!");
        };

        assertThatExceptionOfType(NumberFormatException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void checkedExceptionsInCheckedRunnableDoNotTriggerCastClassException() {
        Transactional transactional = this.buildTransactional();

        CheckedRunnable genericTask = () -> {
            boolean branch = true;
            if (branch) {
                throw new GeneralSecurityException("uh oh!");
            }

            throw new IOException("nope");
        };

        CheckedRunnable<IOException> task = (CheckedRunnable<IOException>) genericTask;

        assertThatExceptionOfType(GeneralSecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

    @Test
    void checkedExceptionsInCheckedSupplierDoNotTriggerCastClassException() {
        Transactional transactional = this.buildTransactional();

        CheckedSupplier genericTask = () -> {
            boolean branch = true;
            if (branch) {
                throw new GeneralSecurityException("uh oh!");
            }

            throw new IOException("nope");
        };

        CheckedSupplier<String, IOException> task = (CheckedSupplier<String, IOException>) genericTask;

        assertThatExceptionOfType(GeneralSecurityException.class).isThrownBy(() -> transactional.checkedExecute(task));
    }

}
