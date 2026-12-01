package com.ourdate.api.user;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * "Delete my account and data". In order:
 * <ol>
 * <li>In one transaction: every {@link UserDeletionListener} (couples leaves the couple first),
 * then the {@code app_user} row. Tables referencing {@code app_user(id)} with
 * {@code ON DELETE CASCADE} go with it. Any failure rolls all of it back.</li>
 * <li>After commit: the Supabase auth account (email, Google identity), if the service role key
 * is configured. Retrying the request is safe if this step fails.</li>
 * </ol>
 */
@Service
public class AccountDeletionService {

	private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

	private final AppUserRepository users;

	private final ObjectProvider<UserDeletionListener> listeners;

	private final TransactionTemplate transaction;

	private final SupabaseAdminClient supabaseAdmin;

	public AccountDeletionService(AppUserRepository users, ObjectProvider<UserDeletionListener> listeners,
			PlatformTransactionManager transactionManager, SupabaseAdminClient supabaseAdmin) {
		this.users = users;
		this.listeners = listeners;
		this.transaction = new TransactionTemplate(transactionManager);
		this.supabaseAdmin = supabaseAdmin;
	}

	public void deleteAccount(UUID userId) {
		this.transaction.executeWithoutResult(status -> {
			this.listeners.orderedStream().forEach(listener -> listener.beforeUserDeleted(userId));
			this.users.deleteRowById(userId);
		});
		log.info("Deleted the data of user {}", userId);
		this.supabaseAdmin.deleteAuthUser(userId);
	}

}
