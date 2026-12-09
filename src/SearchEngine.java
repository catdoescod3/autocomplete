import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.Comparator;

public class SearchEngine implements Runnable
{
    public long search(String prefix)
    {
        tasks.removeIf(task -> task.type == TaskType.SEARCH_SUFFIX);
        long version = this.version++;
        tasks.add(new Task(TaskType.SEARCH_SUFFIX, prefix, version));
        return version;
    }

    public void addWord(String word)
    {
        tasks.add(new Task(TaskType.ADD_WORD, word, 0));
    }

    public void stop()
    {
        tasks.add(new Task(TaskType.STOP, null, 0));
    }

    public SearchEngine(Consumer<SearchResult> searchCallback)
    {
        this.searchCallback = searchCallback;
        this.tasks = new LinkedBlockingQueue<>();
        this.trie = new Trie();
        this.engineThread = new Thread(this, "search_engine");
        engineThread.setDaemon(true);
        engineThread.start();
    }

    @Override
    public void run()
    {
        try
        {
            while (true)
            {
                Task task = tasks.take();
                switch(task.type)
                {
                    case ADD_WORD -> 
                    {
                        trie.addWord(task.data); 
                        break;
                    }

                    case SEARCH_SUFFIX ->
                    {
                        //Sort suffixes before sending back
                        List<String> suffixes = trie.suffixes(task.data).stream()
                            .sorted(Comparator.comparingInt(String::length)
                                            .thenComparing(Comparator.naturalOrder()))
                            .toList();
                        searchCallback.accept(new SearchResult(task.data, suffixes, task.version));
                        break;
                    }

                    case STOP ->
                    {
                        return;
                    }
                }
            }
        }
        catch (InterruptedException e)
        {
            e.printStackTrace();
        }
    }

    private record Task(TaskType type, String data, long version) {}

    private enum TaskType
    {
        ADD_WORD,
        SEARCH_SUFFIX,
        STOP
    }

    private Consumer<SearchResult> searchCallback;
    private BlockingQueue<Task> tasks;
    private Trie trie;
    private long version;
    private Thread engineThread;

}
