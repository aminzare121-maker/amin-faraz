package android.content.res;import java.io.*;public class AssetManager{public InputStream open(String p){return new ByteArrayInputStream("12345678-1234-1234-1234-123456789abc\n".getBytes());}}
