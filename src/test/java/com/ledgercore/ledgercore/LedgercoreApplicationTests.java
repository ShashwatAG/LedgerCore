package com.ledgercore.ledgercore;
import com.ledgercore.ledgercore.common.exception.InsufficientFundsException;
import com.ledgercore.ledgercore.ledger.dto.TransactionHistoryResponse;
import com.ledgercore.ledgercore.ledger.service.LedgerService;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import com.ledgercore.ledgercore.account.entity.Account;
import com.ledgercore.ledgercore.account.repository.AccountRepository;
import com.ledgercore.ledgercore.common.exception.IdempotencyKeyConflictException;
import com.ledgercore.ledgercore.ledger.entity.LedgerEntry;
import com.ledgercore.ledgercore.ledger.repository.LedgerEntryRepository;
import com.ledgercore.ledgercore.ledger.repository.LedgerTransactionRepository;
import com.ledgercore.ledgercore.transfer.dto.TransferRequest;
import com.ledgercore.ledgercore.transfer.dto.TransferResponse;
import com.ledgercore.ledgercore.transfer.repository.IdempotencyRecordRepository;
import com.ledgercore.ledgercore.transfer.service.TransferService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.http.MediaType;

import com.ledgercore.ledgercore.auth.dto.RegisterRequest;
import com.ledgercore.ledgercore.auth.dto.RegistrationResponse;
import java.util.List;
import java.util.UUID;

import com.ledgercore.ledgercore.auth.dto.RegisterRequest;
import com.ledgercore.ledgercore.auth.dto.RegistrationResponse;
import com.ledgercore.ledgercore.auth.service.AuthService;
import com.ledgercore.ledgercore.common.exception.EmailAlreadyExistsException;
import com.ledgercore.ledgercore.user.entity.User;
import com.ledgercore.ledgercore.user.repository.UserRepository;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.util.Set;
import com.ledgercore.ledgercore.auth.dto.LoginRequest;
import com.ledgercore.ledgercore.auth.dto.TokenResponse;
import com.ledgercore.ledgercore.common.exception.InvalidCredentialsException;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import com.ledgercore.ledgercore.user.entity.User;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LedgercoreApplicationTests {
	@Autowired
	private LedgerService ledgerService;

	@Autowired
	private AuthService authService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private Validator validator;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private MockMvc mockMvc;

	@Container
	static final PostgreSQLContainer<?> postgres =
			new PostgreSQLContainer<>("postgres:16")
					.withDatabaseName("ledgercore_test")
					.withUsername("ledger")
					.withPassword("ledger_test");

	@DynamicPropertySource
	static void configureDatabase(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
	}

	@Autowired
	private TransferService transferService;

	@Autowired
	private AccountRepository accountRepository;

	@Autowired
	private LedgerTransactionRepository transactionRepository;

	@Autowired
	private LedgerEntryRepository entryRepository;

	@Autowired
	private IdempotencyRecordRepository idempotencyRepository;

	@Test
	void contextLoads() {
		assertTrue(postgres.isRunning());
	}

	@Test
	void successfulTransferAndIdempotentRetry() {

		// Record initial database counts.
		long transactionsBefore = transactionRepository.count();
		long entriesBefore = entryRepository.count();
		long idempotencyRecordsBefore = idempotencyRepository.count();

		// Create two customer accounts.
		Account sender = createAccount(91001L, 100_000L);
		Account receiver = createAccount(91002L, 0L);

		String key = "integration-success-" + UUID.randomUUID();

		TransferRequest request = new TransferRequest(
				sender.getId(),
				receiver.getId(),
				25_000L
		);

		// First transfer.
		TransferResponse firstResponse =
				transferService.transfer(key, request);

		assertEquals("COMPLETED", firstResponse.status());

		// Verify the actual database balances.
		assertEquals(
				75_000L,
				accountRepository.findById(sender.getId())
						.orElseThrow()
						.getCachedBalance()
		);

		assertEquals(
				25_000L,
				accountRepository.findById(receiver.getId())
						.orElseThrow()
						.getCachedBalance()
		);

		// Retry exactly the same request with the same key.
		TransferResponse retryResponse =
				transferService.transfer(key, request);

		// It must return the original transaction.
		assertEquals(
				firstResponse.transactionId(),
				retryResponse.transactionId()
		);

		// Only one transaction and one idempotency record are created.
		assertEquals(
				transactionsBefore + 1,
				transactionRepository.count()
		);

		assertEquals(
				idempotencyRecordsBefore + 1,
				idempotencyRepository.count()
		);

		// Exactly two ledger entries must exist for this transfer.
		assertEquals(
				entriesBefore + 2,
				entryRepository.count()
		);

		List<LedgerEntry> transferEntries =
				entryRepository.findAll()
						.stream()
						.filter(entry -> entry.getAmount() == 25_000L)
						.toList();

		assertEquals(2, transferEntries.size());

		assertTrue(
				transferEntries.stream()
						.anyMatch(entry -> "DEBIT".equals(entry.getDirection()))
		);

		assertTrue(
				transferEntries.stream()
						.anyMatch(entry -> "CREDIT".equals(entry.getDirection()))
		);
	}

	@Test
	void reusingIdempotencyKeyWithDifferentRequestIsRejected() {

		Account sender = createAccount(91003L, 100_000L);
		Account receiver = createAccount(91004L, 0L);

		String key = "integration-conflict-" + UUID.randomUUID();

		TransferRequest originalRequest = new TransferRequest(
				sender.getId(),
				receiver.getId(),
				40_000L
		);

		// Complete the original transfer.
		transferService.transfer(key, originalRequest);

		long transactionsAfterFirstTransfer =
				transactionRepository.count();

		long entriesAfterFirstTransfer =
				entryRepository.count();

		// Reuse the same key with a different amount.
		TransferRequest differentRequest = new TransferRequest(
				sender.getId(),
				receiver.getId(),
				20_000L
		);

		assertThrows(
				IdempotencyKeyConflictException.class,
				() -> transferService.transfer(key, differentRequest)
		);

		// The original balances must remain unchanged.
		assertEquals(
				60_000L,
				accountRepository.findById(sender.getId())
						.orElseThrow()
						.getCachedBalance()
		);

		assertEquals(
				40_000L,
				accountRepository.findById(receiver.getId())
						.orElseThrow()
						.getCachedBalance()
		);

		// No additional transaction or ledger entries.
		assertEquals(
				transactionsAfterFirstTransfer,
				transactionRepository.count()
		);

		assertEquals(
				entriesAfterFirstTransfer,
				entryRepository.count()
		);
	}
	@Test
	void concurrentTransfersCannotSpendSameBalanceTwice() throws Exception {

		long transactionsBefore = transactionRepository.count();
		long entriesBefore = entryRepository.count();
		long idempotencyBefore = idempotencyRepository.count();

		// Sender has ₹1,000.
		Account sender = createAccount(91005L, 100_000L);

		Account receiverOne = createAccount(91006L, 0L);
		Account receiverTwo = createAccount(91007L, 0L);

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);

		ExecutorService executor = Executors.newFixedThreadPool(2);

		try {
			Future<TransferResponse> first = executor.submit(() -> {
				ready.countDown();

				if (!start.await(10, TimeUnit.SECONDS)) {
					throw new IllegalStateException("Start signal timed out");
				}

				return transferService.transfer(
						"concurrent-transfer-one-" + UUID.randomUUID(),
						new TransferRequest(
								sender.getId(),
								receiverOne.getId(),
								80_000L
						)
				);
			});

			Future<TransferResponse> second = executor.submit(() -> {
				ready.countDown();

				if (!start.await(10, TimeUnit.SECONDS)) {
					throw new IllegalStateException("Start signal timed out");
				}

				return transferService.transfer(
						"concurrent-transfer-two-" + UUID.randomUUID(),
						new TransferRequest(
								sender.getId(),
								receiverTwo.getId(),
								80_000L
						)
				);
			});

			// Ensure both requests are ready before releasing them.
			assertTrue(
					ready.await(10, TimeUnit.SECONDS),
					"Both transfer requests should become ready"
			);

			start.countDown();

			int successfulTransfers = 0;
			int insufficientFundsFailures = 0;

			for (Future<TransferResponse> future : List.of(first, second)) {

				try {
					TransferResponse response =
							future.get(20, TimeUnit.SECONDS);

					assertEquals("COMPLETED", response.status());
					successfulTransfers++;

				} catch (ExecutionException exception) {

					assertTrue(
							exception.getCause() instanceof InsufficientFundsException,
							"Unexpected transfer failure: " + exception.getCause()
					);

					insufficientFundsFailures++;
				}
			}

			assertEquals(1, successfulTransfers);
			assertEquals(1, insufficientFundsFailures);

		} finally {
			start.countDown();
			executor.shutdownNow();
		}

		// Verify the final sender balance.
		assertEquals(
				20_000L,
				accountRepository.findById(sender.getId())
						.orElseThrow()
						.getCachedBalance()
		);

		long receiverOneBalance =
				accountRepository.findById(receiverOne.getId())
						.orElseThrow()
						.getCachedBalance();

		long receiverTwoBalance =
				accountRepository.findById(receiverTwo.getId())
						.orElseThrow()
						.getCachedBalance();

		// Exactly one receiver should receive ₹800.
		assertTrue(
				(receiverOneBalance == 80_000L && receiverTwoBalance == 0L)
						|| (receiverOneBalance == 0L && receiverTwoBalance == 80_000L)
		);

		assertEquals(
				transactionsBefore + 1,
				transactionRepository.count()
		);

		assertEquals(
				entriesBefore + 2,
				entryRepository.count()
		);

		assertEquals(
				idempotencyBefore + 1,
				idempotencyRepository.count()
		);
	}
	@Test
	void transactionHistoryIsPaginatedAndAccountSpecific() {

		User senderUser = registerOwnershipTestUser();
		User receiverUser = registerOwnershipTestUser();

		Account sender = createAccount(senderUser, 100_000L);
		Account receiver = createAccount(receiverUser, 0L);

		TransferResponse firstTransfer =
				transferService.transfer(
						"history-first-" + UUID.randomUUID(),
						new TransferRequest(
								sender.getId(),
								receiver.getId(),
								10_000L
						)
				);

		TransferResponse secondTransfer =
				transferService.transfer(
						"history-second-" + UUID.randomUUID(),
						new TransferRequest(
								sender.getId(),
								receiver.getId(),
								20_000L
						)
				);

		TransactionHistoryResponse firstPage =
				ledgerService.getAccountTransactions(
						senderUser.getId(),
						sender.getId(),
						0,
						1
				);

		assertEquals(2, firstPage.totalElements());
		assertEquals(2, firstPage.totalPages());
		assertTrue(firstPage.first());
		assertFalse(firstPage.last());

		assertEquals(
				secondTransfer.transactionId(),
				firstPage.transactions().get(0).transactionId()
		);

		assertEquals(
				"DEBIT",
				firstPage.transactions().get(0).direction()
		);

		assertEquals(
				20_000L,
				firstPage.transactions().get(0).amountPaise()
		);

		TransactionHistoryResponse secondPage =
				ledgerService.getAccountTransactions(
						senderUser.getId(),
						sender.getId(),
						1,
						1
				);

		assertEquals(1, secondPage.transactions().size());
		assertTrue(secondPage.last());

		assertEquals(
				firstTransfer.transactionId(),
				secondPage.transactions().get(0).transactionId()
		);

		TransactionHistoryResponse receiverHistory =
				ledgerService.getAccountTransactions(
						receiverUser.getId(),
						receiver.getId(),
						0,
						10
				);

		assertEquals(2, receiverHistory.totalElements());

		assertTrue(
				receiverHistory.transactions()
						.stream()
						.allMatch(entry ->
								"CREDIT".equals(entry.direction()))
		);
	}

	@Test
	void registrationNormalizesEmailAndHashesPassword() {

		String email =
				"LedgerCore.Test+" + UUID.randomUUID() + "@Example.com";

		String rawPassword = "VerySecurePassword123!";

		RegistrationResponse response =
				authService.register(
						new RegisterRequest(email, rawPassword)
				);

		User savedUser = userRepository.findById(response.userId())
				.orElseThrow();

		assertEquals(
				email.toLowerCase(Locale.ROOT),
				savedUser.getEmail()
		);

		assertEquals(savedUser.getEmail(), response.email());

		assertNotEquals(
				rawPassword,
				savedUser.getPasswordHash()
		);

		assertTrue(
				savedUser.getPasswordHash().startsWith("{bcrypt}")
		);

		assertTrue(
				passwordEncoder.matches(
						rawPassword,
						savedUser.getPasswordHash()
				)
		);
	}

	@Test
	void registrationRejectsDuplicateEmailCaseInsensitively() {

		String email =
				"duplicate+" + UUID.randomUUID() + "@example.com";

		authService.register(
				new RegisterRequest(email, "VerySecurePassword123!")
		);

		assertThrows(
				EmailAlreadyExistsException.class,
				() -> authService.register(
						new RegisterRequest(
								email.toUpperCase(Locale.ROOT),
								"AnotherSecurePassword456!"
						)
				)
		);
	}

	@Test
	void registrationRejectsInvalidEmailAndShortPassword() {

		RegisterRequest invalidRequest =
				new RegisterRequest(
						"not-an-email",
						"short"
				);

		Set<ConstraintViolation<RegisterRequest>> violations =
				validator.validate(invalidRequest);

		assertFalse(violations.isEmpty());

		assertTrue(
				violations.stream()
						.anyMatch(v ->
								v.getPropertyPath().toString().equals("email"))
		);

		assertTrue(
				violations.stream()
						.anyMatch(v ->
								v.getPropertyPath().toString().equals("password"))
		);
	}

	@Test
	void loginReturnsValidSignedJwt() {

		String email = "jwt+" + UUID.randomUUID() + "@example.com";
		String password = "VerySecurePassword123!";

		RegistrationResponse registration =
				authService.register(
						new RegisterRequest(email, password)
				);

		TokenResponse response =
				authService.login(
						new LoginRequest(email, password)
				);

		assertEquals("Bearer", response.tokenType());
		assertEquals(900L, response.expiresIn());

		Jwt decoded = jwtDecoder.decode(response.accessToken());

		assertEquals(
				registration.userId().toString(),
				decoded.getSubject()
		);

		assertEquals(
				"ledgercore",
				decoded.getClaims().get("iss").toString()
		);

		assertEquals(
				email.toLowerCase(Locale.ROOT),
				decoded.getClaimAsString("email")
		);

		assertNotNull(decoded.getIssuedAt());
		assertNotNull(decoded.getExpiresAt());

		assertTrue(
				decoded.getExpiresAt().isAfter(decoded.getIssuedAt())
		);
	}

	@Test
	void loginRejectsIncorrectPassword() {

		String email = "wrong-password+" +
				UUID.randomUUID() + "@example.com";

		authService.register(
				new RegisterRequest(
						email,
						"VerySecurePassword123!"
				)
		);

		assertThrows(
				InvalidCredentialsException.class,
				() -> authService.login(
						new LoginRequest(
								email,
								"IncorrectPassword123!"
						)
				)
		);
	}

	@Test
	void loginRejectsUnknownEmail() {

		assertThrows(
				InvalidCredentialsException.class,
				() -> authService.login(
						new LoginRequest(
								"unknown+" + UUID.randomUUID() + "@example.com",
								"VerySecurePassword123!"
						)
				)
		);
	}

	@Test
	void jwtDecoderRejectsExpiredToken() {

		Instant now = Instant.now();

		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer("ledgercore")
				.subject("expired-test-user")
				.issuedAt(now.minusSeconds(7200))
				.expiresAt(now.minusSeconds(3600))
				.build();

		JwsHeader header = JwsHeader
				.with(MacAlgorithm.HS256)
				.build();

		String expiredToken = jwtEncoder.encode(
				JwtEncoderParameters.from(header, claims)
		).getTokenValue();

		assertThrows(
				JwtException.class,
				() -> jwtDecoder.decode(expiredToken)
		);
	}

	@Test
	void authenticatedUserCanCreateAndAccessOwnAccount() throws Exception {

		User user = registerOwnershipTestUser();

		// Create an account using the authenticated JWT.
		mockMvc.perform(post("/api/accounts")
						.with(jwt().jwt(token ->
								token.subject(user.getId().toString())))
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
                            {
                                "currency": "INR"
                            }
                            """))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.ownerId").value(user.getId()))
				.andExpect(jsonPath("$.currency").value("INR"));

		Account account = accountRepository
				.findByUser_IdAndCurrency(user.getId(), "INR")
				.orElseThrow();

		// Access own account details.
		mockMvc.perform(get("/api/accounts/" + account.getId())
						.with(jwt().jwt(token ->
								token.subject(user.getId().toString()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(account.getId()));

		// Access own balance.
		mockMvc.perform(get(
						"/api/accounts/" + account.getId() + "/balance")
						.with(jwt().jwt(token ->
								token.subject(user.getId().toString()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.balancePaise").value(0));

		// Access own transaction history.
		mockMvc.perform(get(
						"/api/accounts/" + account.getId() + "/transactions")
						.with(jwt().jwt(token ->
								token.subject(user.getId().toString()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void authenticatedUserCannotAccessAnotherUsersAccount() throws Exception {

		User userA = registerOwnershipTestUser();
		User userB = registerOwnershipTestUser();

		// Create an account belonging to User B.
		Account accountB = accountRepository.saveAndFlush(
				new Account(userB, "INR")
		);

		// User A attempts to access User B's account.
		mockMvc.perform(get("/api/accounts/" + accountB.getId())
						.with(jwt().jwt(token ->
								token.subject(userA.getId().toString()))))
				.andExpect(status().isNotFound());

		// User A attempts to access User B's balance.
		mockMvc.perform(get(
						"/api/accounts/" + accountB.getId() + "/balance")
						.with(jwt().jwt(token ->
								token.subject(userA.getId().toString()))))
				.andExpect(status().isNotFound());

		// User A cannot access User B's transaction history.
		mockMvc.perform(get(
						"/api/accounts/" + accountB.getId() + "/transactions")
						.with(jwt().jwt(token ->
								token.subject(userA.getId().toString()))))
				.andExpect(status().isNotFound());
	}





	private User registerOwnershipTestUser() {

		String email =
				"ownership+" + UUID.randomUUID() + "@example.com";

		RegistrationResponse response = authService.register(
				new RegisterRequest(
						email,
						"VerySecurePassword123!"
				)
		);

		return userRepository.findById(response.userId())
				.orElseThrow();
	}

	private Account createAccount(
			User user,
			long initialBalancePaise) {

		Account account = new Account(user, "INR");

		if (initialBalancePaise > 0) {
			account.credit(initialBalancePaise);
		}

		return accountRepository.saveAndFlush(account);
	}

	private Account createAccount(
			Long ownerId,
			long initialBalancePaise) {

		Account account = new Account(ownerId, "INR");

		if (initialBalancePaise > 0) {
			account.credit(initialBalancePaise);
		}

		return accountRepository.saveAndFlush(account);
	}
}