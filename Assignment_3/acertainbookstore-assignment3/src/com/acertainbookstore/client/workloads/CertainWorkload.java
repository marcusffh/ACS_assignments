/**
 * 
 */
package com.acertainbookstore.client.workloads;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.acertainbookstore.business.CertainBookStore;
import com.acertainbookstore.client.BookStoreHTTPProxy;
import com.acertainbookstore.client.StockManagerHTTPProxy;
import com.acertainbookstore.interfaces.BookStore;
import com.acertainbookstore.interfaces.StockManager;
import com.acertainbookstore.utils.BookStoreConstants;
import com.acertainbookstore.utils.BookStoreException;

/**
 * 
 * CertainWorkload class runs the workloads by different workers concurrently.
 * It configures the environment for the workers using WorkloadConfiguration
 * objects and reports the metrics
 * 
 */
public class CertainWorkload {

	/** System property setting the number of concurrent clients (-Dclients=N). */
	private static final String PROPERTY_KEY_CLIENTS = "clients";
	private static final int DEFAULT_CLIENTS = 10;

	private static final int NUM_INITIAL_BOOKS = 1000;

	/** Fixed so that every run starts from an identical bookstore. */
	private static final int INITIAL_BOOKS_SEED = 42;

	private static final double NANOS_PER_SEC = 1e9;
	private static final double NANOS_PER_MICRO = 1e3;

	/**
	 * @param args
	 */
	public static void main(String[] args) throws Exception {
		int numConcurrentWorkloadThreads = Integer.getInteger(PROPERTY_KEY_CLIENTS, DEFAULT_CLIENTS);
		String serverAddress = "http://localhost:8081";
		boolean localTest = true;
		List<WorkerRunResult> workerRunResults = new ArrayList<WorkerRunResult>();
		List<Future<WorkerRunResult>> runResults = new ArrayList<Future<WorkerRunResult>>();

		// Initialize the RPC interfaces if its not a localTest, the variable is
		// overriden if the property is set
		String localTestProperty = System
				.getProperty(BookStoreConstants.PROPERTY_KEY_LOCAL_TEST);
		localTest = (localTestProperty != null) ? Boolean
				.parseBoolean(localTestProperty) : localTest;

		BookStore bookStore = null;
		StockManager stockManager = null;
		if (localTest) {
			CertainBookStore store = new CertainBookStore();
			bookStore = store;
			stockManager = store;
		} else {
			stockManager = new StockManagerHTTPProxy(serverAddress + "/stock");
			bookStore = new BookStoreHTTPProxy(serverAddress);
		}

		ExecutorService exec = Executors
				.newFixedThreadPool(numConcurrentWorkloadThreads);
		int numBooksBefore;
		int numBooksAfter;

		try {
			// Generate data in the bookstore before running the workload
			initializeBookStoreData(bookStore, stockManager);
			numBooksBefore = stockManager.getBooks().size();

			for (int i = 0; i < numConcurrentWorkloadThreads; i++) {
				WorkloadConfiguration config = new WorkloadConfiguration(bookStore,
						stockManager);
				Worker workerTask = new Worker(config);
				// Keep the futures to wait for the result from the thread
				runResults.add(exec.submit(workerTask));
			}

			// Get the results from the threads using the futures returned
			for (Future<WorkerRunResult> futureRunResult : runResults) {
				WorkerRunResult runResult = futureRunResult.get(); // blocking call
				workerRunResults.add(runResult);
			}

			numBooksAfter = stockManager.getBooks().size();
		} finally {
			// Also on failure, since their threads would keep the program alive
			exec.shutdownNow(); // shutdown the executor

			// Stop the clients if not localTest
			if (!localTest) {
				((BookStoreHTTPProxy) bookStore).stop();
				((StockManagerHTTPProxy) stockManager).stop();
			}
		}

		System.out.println("mode: " + (localTest ? "local" : "rpc"));
		System.out.println("books before: " + numBooksBefore);
		System.out.println("books after: " + numBooksAfter);
		reportMetric(workerRunResults);
	}

	/**
	 * Computes the metrics and prints them, one "name: value" pair per line
	 * 
	 * @param workerRunResults
	 */
	public static void reportMetric(List<WorkerRunResult> workerRunResults) {
		double throughput = 0; // successful customer interactions per second
		long customerTimeInNanoSecs = 0;
		long successfulCustomerRuns = 0;
		long customerRuns = 0;
		long successfulRuns = 0;
		long totalRuns = 0;

		for (WorkerRunResult result : workerRunResults) {
			// Aggregate throughput is the sum of the workers' own throughputs
			throughput += result.getSuccessfulFrequentBookStoreInteractionRuns()
					/ (result.getElapsedTimeInNanoSecs() / NANOS_PER_SEC);

			customerTimeInNanoSecs += result.getSuccessfulFrequentBookStoreInteractionTimeInNanoSecs();
			successfulCustomerRuns += result.getSuccessfulFrequentBookStoreInteractionRuns();
			customerRuns += result.getTotalFrequentBookStoreInteractionRuns();
			successfulRuns += result.getSuccessfulInteractions();
			totalRuns += result.getTotalRuns();
		}

		double latencyInMicroSecs = customerTimeInNanoSecs / NANOS_PER_MICRO / successfulCustomerRuns;

		print("clients", "%d", workerRunResults.size());
		print("throughput (customer interactions/s)", "%.2f", throughput);
		print("latency (us)", "%.2f", latencyInMicroSecs);
		print("unsuccessful interactions (%)", "%.2f", 100.0 * (totalRuns - successfulRuns) / totalRuns);
		print("customer interactions (%)", "%.2f", 100.0 * customerRuns / totalRuns);
	}

	/** Prints a metric with a decimal point regardless of the system language. */
	private static void print(String name, String format, Object value) {
		System.out.println(name + ": " + String.format(Locale.ROOT, format, value));
	}

	/**
	 * Generate the data in bookstore before the workload interactions are run
	 * 
	 * Ignores the serverAddress if its a localTest
	 * 
	 */
	public static void initializeBookStoreData(BookStore bookStore,
			StockManager stockManager) throws BookStoreException {
		// A remote server keeps the books from earlier runs
		stockManager.removeAllBooks();

		BookSetGenerator generator = new BookSetGenerator(INITIAL_BOOKS_SEED);
		stockManager.addBooks(generator.nextSetOfStockBooks(NUM_INITIAL_BOOKS));
	}
}
