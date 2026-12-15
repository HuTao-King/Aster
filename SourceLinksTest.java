package app.hutaoking.mellow;
import java.io.*;
import java.nio.file.*;
public class SourceLinksTest {
 public static void main(String[] args)throws Exception{
    String show="<a href=\"/v/91.html\" title=\"名侦探柯南\">";
    String other="<a href=\"/v/55.html\" title=\"名侦探柯南 剧场版\">";
    String ep="<a href=\"/p/91-1-42.html\">第 03 话</a>";
    assert SourceLinks.findShow(other,"名侦探柯南")==null;
    assert "91".equals(SourceLinks.findShow(other+show,"名侦探柯南"));
    assert SourceLinks.findShow(show+show.replace("91","92"),"名侦探柯南")==null;
    assert SourceLinks.findEpisode(ep,"91","3").endsWith("91-1-42.html");
    assert SourceLinks.findEpisode(ep,"91","42")==null;
    assert SourceLinks.findEpisode(ep,"91","SP")==null;
    assert SourceLinks.findEpisode(ep,"91","3.5")==null;
    assert SourceLinks.findEpisode(ep,"92","3")==null;
    assert SourceLinks.search("A & B").endsWith("A%20%26%20B");
    assert SourceLinks.load(new FileInputStream("sources.tsv")).size()>1000;
    if(args.length>0){
        String hits=Files.readString(Paths.get(args[0],"conan-search.html"));
        String pages=Files.readString(Paths.get(args[0],"conan.html"));
        String id=SourceLinks.findShow(hits,"名侦探柯南");
        assert "91".equals(id);
        assert SourceLinks.findEpisode(pages,id,"1").endsWith("/p/91-1-1.html");
        assert SourceLinks.findEpisode(pages,id,"1283").endsWith("/p/91-1-1283.html");
    }
    System.out.println("Source matching passed");
 }
}
