package edu.atlas;

import java.util.Iterator;
import java.util.NoSuchElementException;

public final class SinglyLinkedList<T> implements Iterable<T> {
    private Node<T> head;
    private int size;

    public void add(T value) {
        Node<T> node = new Node<>(value);
        if (head == null) { head = node; } else {
            Node<T> current = head;
            while (current.next != null) current = current.next;
            current.next = node;
        }
        size++;
    }

    public T removeFirst() {
        if (head == null) throw new NoSuchElementException("List is empty");
        T value = head.value;
        head = head.next;
        size--;
        return value;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    @Override public Iterator<T> iterator() {
        return new Iterator<>() {
            private Node<T> current = head;
            public boolean hasNext() { return current != null; }
            public T next() {
                if (current == null) throw new NoSuchElementException();
                T value = current.value;
                current = current.next;
                return value;
            }
        };
    }

    private static final class Node<T> {
        private final T value;
        private Node<T> next;
        private Node(T value) { this.value = value; }
    }
}
