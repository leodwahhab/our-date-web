package com.ourdate.api.user;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;

class AccountDeletionServiceTest {

	static final UUID USER_ID = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	AppUserRepository users = mock();

	UserDeletionListener couples = mock();

	UserDeletionListener other = mock();

	@SuppressWarnings("unchecked")
	ObjectProvider<UserDeletionListener> listeners = mock(ObjectProvider.class);

	PlatformTransactionManager transactionManager = mock();

	SupabaseAdminClient supabaseAdmin = mock();

	AccountDeletionService service = new AccountDeletionService(users, listeners, transactionManager,
			supabaseAdmin);

	@Test
	void runsListenersThenDeletesDataThenTheAuthAccount() {
		given(listeners.orderedStream()).willReturn(Stream.of(couples, other));

		service.deleteAccount(USER_ID);

		InOrder order = inOrder(couples, other, users, transactionManager, supabaseAdmin);
		order.verify(couples).beforeUserDeleted(USER_ID);
		order.verify(other).beforeUserDeleted(USER_ID);
		order.verify(users).deleteRowById(USER_ID);
		order.verify(transactionManager).commit(any());
		order.verify(supabaseAdmin).deleteAuthUser(USER_ID);
	}

	@Test
	void aFailingListenerAbortsTheDeletion() {
		given(listeners.orderedStream()).willReturn(Stream.of(couples, other));
		willThrow(new IllegalStateException("cannot leave")).given(couples).beforeUserDeleted(USER_ID);

		assertThatThrownBy(() -> service.deleteAccount(USER_ID)).isInstanceOf(IllegalStateException.class);

		verify(other, never()).beforeUserDeleted(any());
		verify(users, never()).deleteRowById(any());
		verify(transactionManager).rollback(any());
		verify(supabaseAdmin, never()).deleteAuthUser(any());
	}

}
