import java.util.List;

record SearchResult(String prefix, List<String> suffixes, long version) {}
