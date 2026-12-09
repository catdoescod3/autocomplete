import java.util.List;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.NoSuchElementException;

public class Trie
{   
    private class Node
    {
        Node(char character)
        {
            this.character = character;
            this.children = new CharacterMap<Node>();
            this.isTerminal = false;
        }

        char character;
        CharacterMap<Node> children;
        boolean isTerminal;
    };

    private class CharacterMap<T> implements Iterable<T>
    {
        static final int GROWTH_FACTOR = 2;

        public CharacterMap()
        {
            this.characters = null;
            this.elements = null;
            this.capacity = 0;
            this.size = 0;
        }

        public T get(char character)
        {
            int position = expectedPosition(character);
            return position < size && character == characters[position] 
                ? elements[position] : null;
        }

        public void put(char character, T element)
        {
            int position = expectedPosition(character);
            if (position < size && 
                characters[position] == character)
            {
                return;
            }
            
            if (++size > capacity)
            {
                grow(position);
            }
            else
            {
                shift(position);
            }

            characters[position] = character;
            elements[position] = element;
        }

        @Override
        public Iterator<T> iterator()
        {
            return new Iterator<T>() {

                private int index = 0;

                @Override
                public boolean hasNext()
                {
                    return index < size;
                }

                @Override
                public T next()
                {
                    if (index >= size)
                    {
                        throw new NoSuchElementException();
                    }

                    return elements[index++];
                }
            };
        }

        private void shift(int index)
        {
            for (int i = size - 1; i > index; i--)
            {
                characters[i] = characters[i - 1];
                elements[i] = elements[i - 1];
            }
        }

        private void grow(int savedPosition)
        {
            capacity = Math.max(1, capacity * GROWTH_FACTOR);
            char[] characters = new char[capacity];
            T[] elements = createGenericArray(capacity);
                
            // Copy old arrays into new arrays leaving a lot for insertion
            for (int i = 0, j = 0; j < size; i++, j++)
            {
                if (j == savedPosition)
                {
                    i--;
                    continue;
                }

                characters[j] = this.characters[i];
                elements[j] = this.elements[i];
            }

            this.characters = characters;
            this.elements = elements;
        }
        
        private int expectedPosition(char character)
        {
            int left = 0, right = size - 1;
            int ascii = character;

            while (left <= right)
            {
                int middle = left + ((right - left) / 2);
                int middleCharacter = characters[middle];
                if (middleCharacter == ascii)
                {
                    return middle;
                }

                if (middleCharacter < ascii)
                {
                    left = middle + 1;
                }
                else
                {
                    right = middle - 1;
                }
            }

            return left;
        }

        @SuppressWarnings("unchecked")
        T[] createGenericArray(int size)
        {
            return (T[]) new Object[size];
        }

        private char[] characters;
        private T[]    elements;
        private int    capacity;
        private int    size;
    }

    public Trie()
    {
        this.root = new Node('\0');
    }

    public void addWord(String word)
    {
        if (!verifyWord(word))
        {
            return;
        }

        Node current = root;
        for (char c : word.toCharArray())
        {
            Node next = current.children.get(c);
            if (next == null)
            {
                Node node = new Node(c);   
                current.children.put(c, node);
                current = node;
            }
            else
            {
                current = next;
            }
        }

        current.isTerminal = true; //Mark this node as terminal
    }

    public List<String> suffixes(String prefix)
    {
        List<String> suffixes = new ArrayList<>();
        if (prefix.isEmpty())
        {
            return suffixes;
        }

        Node tail = root;
        for (int i = 0; i < prefix.length(); i++)
        {
            char c = prefix.charAt(i);
            Node next = tail.children.get(c);

            if (next == null)
            {
                return suffixes;
            }
            else
            {
                tail = next;
            }
        }

        StringBuilder sb = new StringBuilder();
        for (Node child : tail.children)
        {
            suffixHelper(suffixes, sb, child);
        }

        return suffixes;
    }

    private void suffixHelper(List<String> suffixes, StringBuilder sb, Node node)
    {
        sb.append(node.character); // Push current character

        if (node.isTerminal)
        {
            suffixes.add(sb.toString()); // Terminal node, add entire suffix
        }

        for (Node child : node.children)
        {
            suffixHelper(suffixes, sb, child); 
        }

        sb.deleteCharAt(sb.length() - 1); // Pop character off stack
    }

    private boolean verifyWord(String word)
    {
        boolean verified = true;
        for (char c : word.toCharArray())
        {
            int ascii = (int) c;
            if (ascii < 32 || ascii > 126)
            {
                verified = false;
                break;
            }
        }

        return verified;
    }

    private Node root;
}
