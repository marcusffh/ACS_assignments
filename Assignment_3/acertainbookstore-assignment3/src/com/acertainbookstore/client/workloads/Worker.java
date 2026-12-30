/**
 * 
 */
package com.acertainbookstore.client.workloads;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;

import com.acertainbookstore.business.Book;
import com.acertainbookstore.business.BookCopy;
import com.acertainbookstore.business.StockBook;
import com.acertainbookstore.interfaces.BookStore;
import com.acertainbookstore.interfaces.StockManager;
import com.acertainbookstore.utils.BookStoreException;

/**
 * 
 * Worker represents the workload runner which runs the workloads with
 * parameters using WorkloadConfiguration and then reports the results
 * 
 * The sets passed to the bookstore are HashSets because the RPC serializer
 * supports no other type of set
 * 
 */
public class Worker implements Callable<WorkerRunResult> {
    private WorkloadConfiguration configuration = null;
    private int numSuccessfulFrequentBookStoreInteraction = 0;
    private int numTotalFrequentBookStoreInteraction = 0;
    private long timeForSuccessfulFrequentBookStoreInteractionInNanoSecs = 0;

    public Worker(WorkloadConfiguration config) {
	configuration = config;
    }

    /**
     * Run the appropriate interaction while trying to maintain the configured
     * distributions
     * 
     * Updates the counts of total runs and successful runs for customer
     * interaction
     * 
     * @param chooseInteraction
     * @return
     */
    private boolean runInteraction(float chooseInteraction) {
	try {
	    float percentRareStockManagerInteraction = configuration.getPercentRareStockManagerInteraction();
	    float percentFrequentStockManagerInteraction = configuration.getPercentFrequentStockManagerInteraction();

	    if (chooseInteraction < percentRareStockManagerInteraction) {
		runRareStockManagerInteraction();
	    } else if (chooseInteraction < percentRareStockManagerInteraction
		    + percentFrequentStockManagerInteraction) {
		runFrequentStockManagerInteraction();
	    } else {
		numTotalFrequentBookStoreInteraction++;
		long startTimeInNanoSecs = System.nanoTime();
		runFrequentBookStoreInteraction();
		timeForSuccessfulFrequentBookStoreInteractionInNanoSecs += System.nanoTime() - startTimeInNanoSecs;
		numSuccessfulFrequentBookStoreInteraction++;
	    }
	} catch (BookStoreException ex) {
	    return false;
	}
	return true;
    }

    /**
     * Run the workloads trying to respect the distributions of the interactions
     * and return result in the end
     */
    public WorkerRunResult call() throws Exception {
	int count = 1;
	long startTimeInNanoSecs = 0;
	long endTimeInNanoSecs = 0;
	int successfulInteractions = 0;
	long timeForRunsInNanoSecs = 0;

	Random rand = new Random();
	float chooseInteraction;

	// Perform the warmup runs
	while (count++ <= configuration.getWarmUpRuns()) {
	    chooseInteraction = rand.nextFloat() * 100f;
	    runInteraction(chooseInteraction);
	}

	count = 1;
	numTotalFrequentBookStoreInteraction = 0;
	numSuccessfulFrequentBookStoreInteraction = 0;
	timeForSuccessfulFrequentBookStoreInteractionInNanoSecs = 0;

	// Perform the actual runs
	startTimeInNanoSecs = System.nanoTime();
	while (count++ <= configuration.getNumActualRuns()) {
	    chooseInteraction = rand.nextFloat() * 100f;
	    if (runInteraction(chooseInteraction)) {
		successfulInteractions++;
	    }
	}
	endTimeInNanoSecs = System.nanoTime();
	timeForRunsInNanoSecs += (endTimeInNanoSecs - startTimeInNanoSecs);
	return new WorkerRunResult(successfulInteractions, timeForRunsInNanoSecs, configuration.getNumActualRuns(),
		numSuccessfulFrequentBookStoreInteraction, numTotalFrequentBookStoreInteraction,
		timeForSuccessfulFrequentBookStoreInteractionInNanoSecs);
    }

    /**
     * Runs the new stock acquisition interaction
     * 
     * @throws BookStoreException
     */
    private void runRareStockManagerInteraction() throws BookStoreException {
	StockManager stockManager = configuration.getStockManager();

	Set<Integer> isbnsInStore = new HashSet<>();
	for (StockBook book : stockManager.getBooks()) {
	    isbnsInStore.add(book.getISBN());
	}

	Set<StockBook> booksToAdd = new HashSet<>();
	for (StockBook book : configuration.getBookSetGenerator()
		.nextSetOfStockBooks(configuration.getNumBooksToAdd())) {
	    if (!isbnsInStore.contains(book.getISBN())) {
		booksToAdd.add(book);
	    }
	}

	stockManager.addBooks(booksToAdd);
    }

    /**
     * Runs the stock replenishment interaction
     * 
     * @throws BookStoreException
     */
    private void runFrequentStockManagerInteraction() throws BookStoreException {
	StockManager stockManager = configuration.getStockManager();

	List<StockBook> books = stockManager.getBooks();
	books.sort(Comparator.comparingInt(StockBook::getNumCopies));
	int numBooks = Math.min(configuration.getNumBooksWithLeastCopies(), books.size());

	Set<BookCopy> copiesToAdd = new HashSet<>();
	for (StockBook book : books.subList(0, numBooks)) {
	    copiesToAdd.add(new BookCopy(book.getISBN(), configuration.getNumAddCopies()));
	}

	stockManager.addCopies(copiesToAdd);
    }

    /**
     * Runs the customer interaction
     * 
     * @throws BookStoreException
     */
    private void runFrequentBookStoreInteraction() throws BookStoreException {
	BookStore bookStore = configuration.getBookStore();

	Set<Integer> editorPickIsbns = new HashSet<>();
	for (Book book : bookStore.getEditorPicks(configuration.getNumEditorPicksToGet())) {
	    editorPickIsbns.add(book.getISBN());
	}

	Set<BookCopy> booksToBuy = new HashSet<>();
	for (int isbn : configuration.getBookSetGenerator().sampleFromSetOfISBNs(editorPickIsbns,
		configuration.getNumBooksToBuy())) {
	    booksToBuy.add(new BookCopy(isbn, configuration.getNumBookCopiesToBuy()));
	}

	bookStore.buyBooks(booksToBuy);
    }

}
