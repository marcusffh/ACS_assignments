package com.acertainbookstore.client.workloads;

import com.acertainbookstore.business.ImmutableStockBook;
import com.acertainbookstore.business.StockBook;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Helper class to generate stockbooks and isbns modelled similar to Random
 * class
 */
public class BookSetGenerator {

	private static final int MIN_TITLE_LENGTH = 5;
	private static final int MAX_TITLE_LENGTH = 40;
	private static final int MIN_AUTHOR_LENGTH = 5;
	private static final int MAX_AUTHOR_LENGTH = 20;
	private static final int MIN_PRICE = 1;
	private static final int MAX_PRICE = 500;
	private static final int MIN_COPIES = 100;
	private static final int MAX_COPIES = 1000;
	private static final float EDITOR_PICK_PROBABILITY = 0.1f;

	private final Random random;

	/** Creates a generator that produces a different sequence on every run. */
	public BookSetGenerator() {
		this.random = new Random();
	}

	/**
	 * Creates a generator that always produces the same sequence for the same
	 * seed.
	 * 
	 * @param seed
	 */
	public BookSetGenerator(int seed) {
		this.random = new Random(seed);
	}

	/**
	 * Returns num randomly selected isbns from the input set, or all of them if
	 * the set holds fewer than num. The input set is not modified.
	 * 
	 * @param num
	 * @return
	 */
	public Set<Integer> sampleFromSetOfISBNs(Set<Integer> isbns, int num) {
		List<Integer> candidates = new ArrayList<>(isbns);
		int sampleSize = Math.min(num, candidates.size());

		// Partial Fisher-Yates shuffle: position i receives a uniformly random
		// element among those not chosen yet, so no isbn is picked twice.
		for (int i = 0; i < sampleSize; i++) {
			int j = randomBetween(i, candidates.size() - 1);
			Collections.swap(candidates, i, j);
		}

		return new HashSet<>(candidates.subList(0, sampleSize));
	}

	/**
	 * Return num stock books with random values and pairwise different isbns.
	 * For now return an ImmutableStockBook
	 * 
	 * @param num
	 * @return
	 */
	public Set<StockBook> nextSetOfStockBooks(int num) {
		// Isbns are drawn first because books with equal isbns but different
		// titles are not equal, so a set of books would keep both.
		Set<Integer> isbns = new HashSet<>();
		while (isbns.size() < num) {
			isbns.add(randomBetween(1, Integer.MAX_VALUE - 1));
		}

		Set<StockBook> books = new HashSet<>();
		for (int isbn : isbns) {
			books.add(nextStockBook(isbn));
		}
		return books;
	}

	private StockBook nextStockBook(int isbn) {
		String title = randomString(MIN_TITLE_LENGTH, MAX_TITLE_LENGTH);
		String author = randomString(MIN_AUTHOR_LENGTH, MAX_AUTHOR_LENGTH);
		float price = randomBetween(MIN_PRICE, MAX_PRICE);
		int numCopies = randomBetween(MIN_COPIES, MAX_COPIES);
		boolean editorPick = random.nextFloat() < EDITOR_PICK_PROBABILITY;

		// A new book has no sale misses and no ratings yet.
		return new ImmutableStockBook(isbn, title, author, price, numCopies, 0, 0, 0, editorPick);
	}

	/** Returns a random lowercase string with a length in [minLength, maxLength]. */
	private String randomString(int minLength, int maxLength) {
		int length = randomBetween(minLength, maxLength);
		StringBuilder builder = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			builder.append((char) ('a' + random.nextInt(26)));
		}
		return builder.toString();
	}

	/** Returns a random integer in [min, max], both inclusive. */
	private int randomBetween(int min, int max) {
		return min + random.nextInt(max - min + 1);
	}

}
