import java.io.*;
import java.util.List;
import java.nio.charset.StandardCharsets;

public class Terminal
{
    static final String ESC = "\033[";
    static final String CLEAR = ESC + "2J";
    static final String HOME = ESC + "H";
    static final String ALT_SCREEN_ON = ESC + "?1049h";
    static final String ALT_SCREEN_OFF = ESC + "?1049l";

    static final String RESET = ESC + "0m";
    static final String UNDERLINE = ESC + "4m";
    static final String GRAY = ESC + "38;5;244m";
    static final String SUGGESTION = ESC + "38;5;81m";      // light blue
    static final String SELECTED = ESC + "38;5;220m";       // gold

    static final int MAX_RESULTS = 5;

    static final String TITLE = "AutoComplete - Connor Taylor v1.0\r\n";

    public Terminal(FileOutputStream out)
    {
        this.out = out;
    }

    public void render(WindowDim size, String prefix, List<String> suffixes, int selected)
    {
        StringBuilder frame = new StringBuilder(CLEAR + HOME);
        frame.append(TITLE);
        frame.append(moveCursor(size.height(), 1));
        frame.append("(CTRL + H for help)");

        int row = Math.max(2, size.height() / 2);
        int column = Math.max(1, size.width() / 2 - prefix.length() / 2);
        int end = column + prefix.length();
        int room = size.width() - end + 1;

        frame.append(moveCursor(row, column));
        frame.append(prefix);

        int total = suffixes.size();
        selected = Math.max(0, Math.min(selected, total - 1));

        int rowsAvailable = Math.max(0, size.height() - 1 - row);
        int shown = Math.min(Math.min(total, MAX_RESULTS), rowsAvailable);
        if (shown < total && shown == rowsAvailable && shown > 0)
        {
            shown--;                                    
        }

        if (shown == 0)
        {
            scroll = 0;
        }
        else
        {
            if (selected < scroll)
            {
                scroll = selected;
            }
            else if (selected >= scroll + shown)
            {
                scroll = selected - shown + 1;
            }

            scroll = Math.max(0, Math.min(scroll, total - shown));
        }

        int hidden = total - shown;

        if (room > 0)
        {
            for (int i = 0; i < shown; i++)
            {
                int index = scroll + i;
                String suffix = suffixes.get(index);
                String visible = suffix.substring(0, Math.min(suffix.length(), room));
                int line = row + 1 + i;

                if (index == selected)
                {
                    frame.append(moveCursor(line, Math.max(1, end - 2)));
                    frame.append(SELECTED).append("> ").append(UNDERLINE).append(visible).append(RESET);
                }
                else
                {
                    frame.append(moveCursor(line, end));
                    frame.append(SUGGESTION).append(visible).append(RESET);
                }
            }

            if (hidden > 0 && shown < rowsAvailable)
            {
                String more = "+ " + hidden;
                frame.append(moveCursor(row + 1 + shown, end));
                frame.append(GRAY);
                frame.append(more, 0, Math.min(more.length(), room));
                frame.append(RESET);
            }
        }

        frame.append(moveCursor(row, end));
        flush(frame);
    }

    public void renderHelp(WindowDim size)
    {
        StringBuilder frame = new StringBuilder(CLEAR + HOME);
        frame.append(TITLE);

        List<String> lines = List.of(
            "Controls",
            "",
            "Type        search for words",
            "Backspace   delete the last character",
            "Enter       add the typed word to the dictionary",
            "Ctrl-J      move the selection down",
            "Ctrl-K      move the selection up",
            "Ctrl-D      clear the search line",
            "Ctrl-A      accept the selected suggestion",
            "Ctrl-H      show / hide this help",
            "Ctrl-C      quit",
            "",
            "Press any key to close");

        alignMiddle(size, lines, frame);
        flush(frame);
    }

    public void restore()
    {
        flush(ALT_SCREEN_OFF);
    }

    public void start()
    {
        flush(ALT_SCREEN_ON);
    }

    private void alignMiddle(WindowDim size, List<String> lines, StringBuilder builder)
    {
        int widest = 0;
        for (String line : lines)
        {
            widest = Math.max(widest, line.length());
        }

        int column = Math.max(1, size.width() / 2 - widest / 2);
        int row = Math.max(2, size.height() / 2 - lines.size() / 2);
        int room = Math.max(0, size.width() - column + 1);

        for (String line : lines)
        {
            if (row > size.height())
            {
                break;
            }

            builder.append(moveCursor(row, column));
            builder.append(line, 0, Math.min(line.length(), room));
            row++;
        }
    }

    private String moveCursor(int row, int column)
    {
        return ESC + row + ";" + column + "H";
    }

    private void flush(StringBuilder builder)
    {
        flush(builder.toString());
    }

    private void flush(String string)
    {
        try
        {
            out.write(string.getBytes(StandardCharsets.UTF_8));
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    private final FileOutputStream out;
    private int scroll;
}
