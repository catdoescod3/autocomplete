import java.io.*;
import java.util.List;
import java.util.Scanner;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class AutoComplete 
{
    private static final int BACKSPACE = 127;
    private static final int ENTER = 13;
    private static final int CTRL_A = controlCode('A');     // accept the selected suggestion
    private static final int CTRL_C = controlCode('C');     // quit
    private static final int CTRL_H = controlCode('H');     // help (byte 8)
    private static final int CTRL_J = controlCode('J');     // selection down (byte 10)
    private static final int CTRL_K = controlCode('K');     // selection up
    private static final int CTRL_D = controlCode('D');     // delete

    private static enum EventType
    {
        SEARCH_RESULT,
        KEY
    }

    private static record Event (
        EventType type,
        int key,
        SearchResult result
    )
    {
        public static Event key(int key)
        {
            return new Event(EventType.KEY, key, null);
        }

        public static Event searchResult(SearchResult result)
        {
            return new Event(EventType.SEARCH_RESULT, -1, result);
        }
    }

    private static String stty(String arguments)
    {
        String input;
        try 
        {
            Process process = new ProcessBuilder("sh", "-c", "stty " + arguments)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .redirectInput(ProcessBuilder.Redirect.INHERIT)
                .start();
            input = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            process.waitFor();
        } 
        catch (IOException | InterruptedException e)
        {
            input = null;
            e.printStackTrace();
        }

        return input;
    }
    
    private static WindowDim size()
    {
        String output = stty("size");
        if (output != null)
        {
            String[] sizeArray = output.split(" ");
            if (sizeArray.length == 2)
            {
                try
                {
                    int height = Integer.parseInt(sizeArray[0]);
                    int width = Integer.parseInt(sizeArray[1]);
                    return new WindowDim(width, height);
                }
                catch (NumberFormatException e) {}
            }
        }

        return new WindowDim(80, 24);
    }

    private static void startInputThread(BlockingQueue<Event> eventQueue)
    {
        Thread inputThread = new Thread(() -> {
            try
            {
                int character;
                while ((character = System.in.read()) != -1)
                {
                    eventQueue.add(Event.key(character));
                }
            }
            catch (IOException e) {}

            eventQueue.add(Event.key(-1));
        }, "input_thread");
        
        inputThread.setDaemon(true);
        inputThread.start();
    }

    private static int controlCode(char c)
    {
        return c & 0x1F;
    }

    private static boolean loadLines(SearchEngine engine, String txtFile)
    {
        try
        {
            Scanner in = new Scanner(new File(txtFile));
            while (in.hasNextLine())
            {
                String line = in.nextLine();
                engine.addWord(line);
            }
        }
        catch (FileNotFoundException e)
        {
            return false;
        }

        return true;
    }

    public static void main(String[] args) throws IOException
    {
        String txtFile = null;
        if (args.length == 1)
        {
            txtFile = args[0];
        }

        String savedSettings = stty("-g");
        FileOutputStream out = new FileOutputStream(FileDescriptor.out);
        Terminal terminal = new Terminal(out);
        BlockingQueue<Event> events = new LinkedBlockingQueue<>();
        SearchEngine engine = new SearchEngine(results -> events.add(Event.searchResult(results)));

        if (txtFile != null)
        {
            loadLines(engine, txtFile);
        }

        stty("raw -echo");
        try
        {
            terminal.start();
            startInputThread(events);

            boolean running = true;
            StringBuilder input = new StringBuilder("autocomplete");
            long latestSearchVersion = 0;
            WindowDim windowDim = size();
            boolean frameDirty = true;
            List<String> suffixes = List.of();
            int selected = 0;
            boolean showHelp = false;

            while (running)
            {
                if (frameDirty)
                {
                    if (showHelp)
                    {
                        terminal.renderHelp(windowDim);
                    }
                    else
                    {
                        terminal.render(windowDim, input.toString(), suffixes, selected);
                    }

                    frameDirty = false;
                }

                Event event = null;
                try
                {
                    event = events.poll(250, TimeUnit.MILLISECONDS);   
                }
                catch (InterruptedException e)
                {}

                if (event == null)
                {
                    WindowDim current = size();
                    if (!windowDim.equals(current))
                    {
                        frameDirty = true;
                        windowDim = current;
                    }

                    continue;
                }

                switch (event.type)
                {
                    case SEARCH_RESULT ->
                    {
                        SearchResult result = event.result;
                        if (latestSearchVersion == result.version())
                        {
                            suffixes = result.suffixes();
                            selected = 0;
                            frameDirty = true;
                        }
                    }

                    case KEY ->
                    {
                        int key = event.key;
                        if (key == CTRL_C || key == -1)
                        {
                            running = false;
                            break;
                        }

                        if (showHelp)
                        {
                            showHelp = false;                   
                        }
                        else if (key == CTRL_H)
                        {
                            showHelp = true;
                        }
                        else if (key == CTRL_D)
                        {
                            input.setLength(0);
                            latestSearchVersion = engine.search(input.toString());
                        }
                        else if (key == CTRL_J)
                        {
                            if (selected < suffixes.size() - 1)
                            {
                                selected++;
                            }
                        }
                        else if (key == CTRL_K)
                        {
                            if (selected > 0)
                            {
                                selected--;
                            }
                        }
                        else if (key == CTRL_A)
                        {
                            if (selected < suffixes.size())
                            {
                                input.append(suffixes.get(selected));
                                latestSearchVersion = engine.search(input.toString());
                                suffixes = List.of();
                                selected = 0;
                            }
                        }
                        else if (key == BACKSPACE)
                        {
                            if (input.length() > 0)
                            {
                                input.setLength(input.length() - 1);
                                latestSearchVersion = engine.search(input.toString()); 
                            }
                        }
                        else if (key == ENTER)
                        {
                            if (input.length() > 0)
                            {
                                engine.addWord(input.toString());
                                input.setLength(0);
                                suffixes = List.of();
                                selected = 0;
                                latestSearchVersion = -1;       
                            }
                        }
                        else if (key >= 32 && key < 127)
                        {
                            input.append((char) key);
                            latestSearchVersion = engine.search(input.toString()); 
                        }

                        frameDirty = true;
                    }
                }
            }
        }
        finally
        {
            terminal.restore();
            stty(savedSettings);
            engine.stop();
        }

    }

}
