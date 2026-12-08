package com.acertainbookstore.client.tests;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.acertainbookstore.business.Book;
import com.acertainbookstore.business.BookCopy;
import com.acertainbookstore.business.SingleLockConcurrentCertainBookStore;
import com.acertainbookstore.business.ImmutableStockBook;
import com.acertainbookstore.business.StockBook;
import com.acertainbookstore.business.TwoLevelLockingConcurrentCertainBookStore;
import com.acertainbookstore.client.BookStoreHTTPProxy;
import com.acertainbookstore.client.StockManagerHTTPProxy;
import com.acertainbookstore.interfaces.BookStore;
import com.acertainbookstore.interfaces.StockManager;
import com.acertainbookstore.utils.BookStoreConstants;
import com.acertainbookstore.utils.BookStoreException;

/**
 * {@link BookStoreTest} tests the {@link BookStore} interface.
 * 
 * @see BookStore
 */
public class BookStoreTest {

	/** The Constant TEST_ISBN. */
	private static final int TEST_ISBN = 3044560;

	/** The Constant NUM_COPIES. */
	private static final int NUM_COPIES = 5;

	/** The local test. */
	private static boolean localTest = true;

	/** Single lock test */
	private static boolean singleLock = true;

	
	/** The store manager. */
	private static StockManager storeManager;

	/** The client. */
	private static BookStore client;

	/**
	 * Sets the up before class.
	 */
	@BeforeClass
	public static void setUpBeforeClass() {
		try {
			String localTestProperty = System.getProperty(BookStoreConstants.PROPERTY_KEY_LOCAL_TEST);
			localTest = (localTestProperty != null) ? Boolean.parseBoolean(localTestProperty) : localTest;
			
			String singleLockProperty = System.getProperty(BookStoreConstants.PROPERTY_KEY_SINGLE_LOCK);
			singleLock = (singleLockProperty != null) ? Boolean.parseBoolean(singleLockProperty) : singleLock;

			if (localTest) {
				if (singleLock) {
					SingleLockConcurrentCertainBookStore store = new SingleLockConcurrentCertainBookStore();
					storeManager = store;
					client = store;
				} else {
					TwoLevelLockingConcurrentCertainBookStore store = new TwoLevelLockingConcurrentCertainBookStore();
					storeManager = store;
					client = store;
				}
			} else {
				storeManager = new StockManagerHTTPProxy("http://localhost:8081/stock");
				client = new BookStoreHTTPProxy("http://localhost:8081");
			}

			storeManager.removeAllBooks();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Helper method to add some books.
	 *
	 * @param isbn
	 *            the isbn
	 * @param copies
	 *            the copies
	 * @throws BookStoreException
	 *             the book store exception
	 */
	public void addBooks(int isbn, int copies) throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		StockBook book = new ImmutableStockBook(isbn, "Test of Thrones", "George RR Testin'", (float) 10, copies, 0, 0,
				0, false);
		booksToAdd.add(book);
		storeManager.addBooks(booksToAdd);
	}

	/**
	 * Helper method to get the default book used by initializeBooks.
	 *
	 * @return the default book
	 */
	public StockBook getDefaultBook() {
		return new ImmutableStockBook(TEST_ISBN, "Harry Potter and JUnit", "JK Unit", (float) 10, NUM_COPIES, 0, 0, 0,
				false);
	}

	/**
	 * Method to add a book, executed before every test case is run.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Before
	public void initializeBooks() throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(getDefaultBook());
		storeManager.addBooks(booksToAdd);
	}

	/**
	 * Method to clean up the book store, execute after every test case is run.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@After
	public void cleanupBooks() throws BookStoreException {
		storeManager.removeAllBooks();
	}

	/**
	 * Tests basic buyBook() functionality.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyAllCopiesDefaultBook() throws BookStoreException {
		// Set of books to buy
		Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, NUM_COPIES));

		// Try to buy books
		client.buyBooks(booksToBuy);

		List<StockBook> listBooks = storeManager.getBooks();
		assertTrue(listBooks.size() == 1);
		StockBook bookInList = listBooks.get(0);
		StockBook addedBook = getDefaultBook();

		assertTrue(bookInList.getISBN() == addedBook.getISBN() && bookInList.getTitle().equals(addedBook.getTitle())
				&& bookInList.getAuthor().equals(addedBook.getAuthor()) && bookInList.getPrice() == addedBook.getPrice()
				&& bookInList.getNumSaleMisses() == addedBook.getNumSaleMisses()
				&& bookInList.getAverageRating() == addedBook.getAverageRating()
				&& bookInList.getNumTimesRated() == addedBook.getNumTimesRated()
				&& bookInList.getTotalRating() == addedBook.getTotalRating()
				&& bookInList.isEditorPick() == addedBook.isEditorPick());
	}

	/**
	 * Tests that books with invalid ISBNs cannot be bought.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyInvalidISBN() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a book with invalid ISBN.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1)); // valid
		booksToBuy.add(new BookCopy(-1, 1)); // invalid

		// Try to buy the books.
		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();

		// Check pre and post state are same.
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that books can only be bought if they are in the book store.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyNonExistingISBN() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a book with ISBN which does not exist.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1)); // valid
		booksToBuy.add(new BookCopy(100000, 10)); // invalid

		// Try to buy the books.
		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();

		// Check pre and post state are same.
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that you can't buy more books than there are copies.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyTooManyBooks() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy more copies than there are in store.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, NUM_COPIES + 1));

		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that you can't buy a negative number of books.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyNegativeNumberOfBookCopies() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a negative number of copies.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, -1));

		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that all books can be retrieved.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetBooks() throws BookStoreException {
		Set<StockBook> booksAdded = new HashSet<StockBook>();
		booksAdded.add(getDefaultBook());

		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, NUM_COPIES, 0, 0, 0, false));

		booksAdded.addAll(booksToAdd);

		storeManager.addBooks(booksToAdd);

		// Get books in store.
		List<StockBook> listBooks = storeManager.getBooks();

		// Make sure the lists equal each other.
		assertTrue(listBooks.containsAll(booksAdded) && listBooks.size() == booksAdded.size());
	}

	/**
	 * Tests that a list of books with a certain feature can be retrieved.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetCertainBooks() throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, NUM_COPIES, 0, 0, 0, false));

		storeManager.addBooks(booksToAdd);

		// Get a list of ISBNs to retrieved.
		Set<Integer> isbnList = new HashSet<Integer>();
		isbnList.add(TEST_ISBN + 1);
		isbnList.add(TEST_ISBN + 2);

		// Get books with that ISBN.
		List<Book> books = client.getBooks(isbnList);

		// Make sure the lists equal each other
		assertTrue(books.containsAll(booksToAdd) && books.size() == booksToAdd.size());
	}

	/**
	 * Tests that books cannot be retrieved if ISBN is invalid.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetInvalidIsbn() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Make an invalid ISBN.
		HashSet<Integer> isbnList = new HashSet<Integer>();
		isbnList.add(TEST_ISBN); // valid
		isbnList.add(-1); // invalid

		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, -1));

		try {
			client.getBooks(isbnList);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}


	/**
	 * Mandatory test 1 : tests that conflicting writes to S are atomic,  as described in the assignment description
	 */

	@Test
	public void MandatoryTest1() throws Exception {

		final int NUM_OPERATIONS_STOCK = 1000;

		//Increase initial stock from 5 to 1000
		Set<BookCopy> copiesToAdd = new HashSet<BookCopy>();
		copiesToAdd.add(new BookCopy(TEST_ISBN, NUM_OPERATIONS_STOCK - NUM_COPIES));
		storeManager.addCopies(copiesToAdd);

		//set of which books to buy
		final Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1));

		//set of which books to add
		final Set<BookCopy> copiesToAddSet = new HashSet<BookCopy>();
		copiesToAddSet.add(new BookCopy(TEST_ISBN, 1));

		//Client 1 repeatedly buys one book
		Thread client1 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_OPERATIONS_STOCK; i++) {
						client.buyBooks(booksToBuy);
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// Client 2 repeatedly adds one book
		Thread client2 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_OPERATIONS_STOCK; i++) {
						storeManager.addCopies(copiesToAddSet);
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// Start both clients and wait for completion.
		client1.start();
		client2.start();

		// Wait for clients to finish
		client1.join();
		client2.join();

		// verify that the number of copies is the same as the initial stock
		List<StockBook> books = storeManager.getBooks();
		assertEquals(NUM_OPERATIONS_STOCK, books.get(0).getNumCopies());
	}


	/**
	 * Mandatory test 2: checks consistency of snapshots, as described in the assignment description
	 */
	@Test
	public void MandatoryTest2() throws Exception {

		// Number of operations performed by each client
		final int NUM_OPERATIONS = 1000;
		final int NUM_READS = 2000;

		//Add books
		addBooks(TEST_ISBN + 1, 10);
		addBooks(TEST_ISBN + 2, 10);
		addBooks(TEST_ISBN + 3, 10);

		// set containing all three books
		final Set<BookCopy> books = new HashSet<BookCopy>();
		books.add(new BookCopy(TEST_ISBN + 1, 1));
		books.add(new BookCopy(TEST_ISBN + 2, 1));
		books.add(new BookCopy(TEST_ISBN + 3, 1));

		// boolean signifying whether an inconsistent snapshot was observed
		final boolean[] inconsistentSnapshot = {false}; // set to false initially

		// Client 1: buys and replenishes all three books.
		Thread client1 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_OPERATIONS; i++) {
						client.buyBooks(books); // buy
						storeManager.addCopies(books); // replenish
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});


		// Client 2 continuously gets inventory snapshots of the three books
		Thread client2 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_READS; i++) {

						List<StockBook> snapshot = storeManager.getBooks();

						int copies1 = -1;
						int copies2 = -1;
						int copies3 = -1;

						// Find the quantities of the three books.
						for (StockBook book : snapshot) {
							if (book.getISBN() == TEST_ISBN + 1)
								copies1 = book.getNumCopies();

							if (book.getISBN() == TEST_ISBN + 2)
								copies2 = book.getNumCopies();

							if (book.getISBN() == TEST_ISBN + 3)
								copies3 = book.getNumCopies();
						}

						// Check whether the snapshot is consistent.
						if (!((copies1 == 9 && copies2 == 9 && copies3 == 9) 	||	 (copies1 == 10 && copies2 == 10 && copies3 == 10))) { // there should either be 9 of each book, or 10 of each book
							inconsistentSnapshot[0] = true;
							break;
						}
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// start threads
		client2.start();
		client1.start();

		// wait for threads to finish
		client1.join();
		client2.join();

		// Check that no inconsistent snapshot was observed.
		assertFalse("An inconsistent snapshot was observed",
				inconsistentSnapshot[0]);
	}

	/**
	 * Mandatory test 3: partial overlap in purchase order. All or nothing semantics
	 */
	@Test
	public void MandatoryTest3() throws Exception {

		// Add three books, each with one copy.
		addBooks(TEST_ISBN + 1, 1);
		addBooks(TEST_ISBN + 2, 1);
		addBooks(TEST_ISBN + 3, 1);

		//Client 1 wants books A and B.
		final Set<BookCopy> client1Books = new HashSet<BookCopy>();
		client1Books.add(new BookCopy(TEST_ISBN + 1, 1));
		client1Books.add(new BookCopy(TEST_ISBN + 2, 1));

		//Client 2 wants books B and C.
		final Set<BookCopy> client2Books = new HashSet<BookCopy>();
		client2Books.add(new BookCopy(TEST_ISBN + 2, 1));
		client2Books.add(new BookCopy(TEST_ISBN + 3, 1));

		// Record whether each purchase succeeds.
		final boolean[] client1Succeeded = {false};
		final boolean[] client2Succeeded = {false};

		//Client 1 attempts to buy A and B.
		Thread client1 = new Thread(new Runnable() {
			public void run() {
				try {
					client.buyBooks(client1Books);
					client1Succeeded[0] = true;
				} catch (BookStoreException e) {
					// Expected if Client 2 buys book B first.
				}
			}
		});

		//Client 2 attempts to buy B and C.
		Thread client2 = new Thread(new Runnable() {
			public void run() {
				try {
					client.buyBooks(client2Books);
					client2Succeeded[0] = true;
				} catch (BookStoreException e) {
					// Expected if Client 1 buys book B first.
				}
			}
		});

		// start thread
		client1.start();
		client2.start();

		// end test
		client1.join();
		client2.join();

		// Get inventory
		List<StockBook> books = storeManager.getBooks();

		//Find the final quantities of A, B and C.
		int copiesA = -1;
		int copiesB = -1;
		int copiesC = -1;

		for (StockBook book : books) {
			if (book.getISBN() == TEST_ISBN + 1)
				copiesA = book.getNumCopies();

			if (book.getISBN() == TEST_ISBN + 2)
				copiesB = book.getNumCopies();

			if (book.getISBN() == TEST_ISBN + 3)
				copiesC = book.getNumCopies();
		}

		// which client succeeded
		assertEquals(true, client1Succeeded[0] != client2Succeeded[0]);

		// NEW: The final inventory must match the successful purchase.
		boolean client1Outcome =
				client1Succeeded[0] && copiesA == 0 && copiesB == 0 && copiesC == 1;

		boolean client2Outcome =
				client2Succeeded[0] && copiesA == 1 && copiesB == 0 && copiesC == 0;

		assertEquals(true, client1Outcome || client2Outcome);
	}


	/**
	 * Mandatory test 4: Multiple readers, should not interfer with each other and should get consistent results
	 */

	/**
	 * Tests multiple concurrent readers accessing the same book.
	 */
	@Test
	public void MandatoryTest4() throws Exception {

		// Number of reads performed by each client.
		final int NUM_READS = 1000;

		// Boolean signifying if a read is incorrect
		final boolean[] incorrectQuantity = {false}; // false means that all reads have been successful

		// Reader 1 repeatedly reads the inventory.
		Thread reader1 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_READS; i++) {
						List<StockBook> books = storeManager.getBooks();

						for (StockBook book : books) {
							if (book.getISBN() == TEST_ISBN
									&& book.getNumCopies() != NUM_COPIES) {
								incorrectQuantity[0] = true;
							}
						}
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// and again for reader 2
		Thread reader2 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_READS; i++) {
						List<StockBook> books = storeManager.getBooks();

						for (StockBook book : books) {
							if (book.getISBN() == TEST_ISBN
									&& book.getNumCopies() != NUM_COPIES) {
								incorrectQuantity[0] = true;
							}
						}
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// and again for reader 3
		Thread reader3 = new Thread(new Runnable() {
			public void run() {
				try {
					for (int i = 0; i < NUM_READS; i++) {
						List<StockBook> books = storeManager.getBooks();

						for (StockBook book : books) {
							if (book.getISBN() == TEST_ISBN
									&& book.getNumCopies() != NUM_COPIES) {
								incorrectQuantity[0] = true;
							}
						}
					}
				} catch (BookStoreException e) {
					throw new RuntimeException(e);
				}
			}
		});

		// start threads
		reader1.start();
		reader2.start();
		reader3.start();

		//end threads
		reader1.join();
		reader2.join();
		reader3.join();

		// check if we read the expected number of reads
		assertFalse("An incorrect book quantity was observed",
				incorrectQuantity[0]);
	}





	/**
	 * Tear down after class.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws BookStoreException {
		storeManager.removeAllBooks();

		if (!localTest) {
			((BookStoreHTTPProxy) client).stop();
			((StockManagerHTTPProxy) storeManager).stop();
		}
	}
}
