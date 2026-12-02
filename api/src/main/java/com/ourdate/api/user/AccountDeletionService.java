package com.ourdate.api.user;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * "Delete my account and data", in one transaction: every {@link UserDeletionListener} (couples
 * leaves the couple first), then the {@code app_user} row. Tables referencing {@code app_user(id)}
 * with {@code ON DELETE CASCADE} go with it, including the sign-in credential
 * ({@code user_credential}). Any failure rolls all of it back. Access tokens already issued stop
 * working because {@link ActiveUserFilter} rejects tokens of deleted accounts.
 */
@Service
public class AccountDeletionService {

	private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

	private final AppUserRepository users;

	private final ObjectProvider<UserDeletionListener> listeners;

	private final TransactionTemplate transaction;

	public AccountDeletionService(AppUserRepository users, ObjectProvider<UserDeletionListener> listeners,
			PlatformTransactionManager transactionManager) {
		this.users = users;
		this.listeners = listeners;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	public void deleteAccount(UUID userId) {
		this.transaction.executeWithoutResult(status -> {
			this.listeners.orderedStream().forEach(listener -> listener.beforeUserDeleted(userId));
			this.users.deleteRowById(userId);
		});
		log.info("Deleted the account and data of user {}", userId);
	}

}
