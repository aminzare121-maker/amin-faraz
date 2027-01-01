package com.amin.voiceassistant.owner;
import java.io.*;import java.nio.charset.StandardCharsets;import java.util.zip.*;
class FastDocParserTest {
 static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError(n);}static void reject(Throwing f){try{f.run();throw new AssertionError("accept "+n);}catch(Exception expected){n++;}}interface Throwing{void run()throws Exception;}
 static byte[] b(String s){return s.getBytes(StandardCharsets.UTF_8);}static byte[] zip(String xml)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(out)){z.putNextEntry(new ZipEntry("word/document.xml"));z.write(b(xml));z.closeEntry();}return out.toByteArray();}
 static String doc(String inside){return "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"+inside+"</w:body></w:document>";}
 public static void main(String[] args)throws Exception{
 String msg="{\"kind\":\"dot_request\"}";
 ok(FastDocParser.plain(b(msg+"\n")).equals(msg));ok(FastDocParser.plain(b("\uFEFF"+msg)).equals(msg));reject(()->FastDocParser.plain(new byte[4097]));reject(()->FastDocParser.plain(new byte[]{(byte)0xC3,0x28}));
 ok(FastDocParser.docx(zip(doc("<w:p><w:r><w:t>{&quot;kind&quot;:</w:t><w:t>&quot;dot_request&quot;}</w:t></w:r></w:p>"))).equals(msg));
 ok(FastDocParser.docx(zip(doc("<w:p/><w:p><w:r><w:t>"+msg+"</w:t></w:r></w:p><w:p/>"))).equals(msg));
 reject(()->FastDocParser.docx(zip(doc("<w:p><w:r><w:t>a</w:t></w:r></w:p><w:p><w:r><w:t>b</w:t></w:r></w:p>"))));
 reject(()->FastDocParser.docx(zip("<!DOCTYPE x [<!ENTITY xx SYSTEM 'file:///etc/passwd'>]>"+doc("<w:p>&xx;</w:p>"))));
 reject(()->FastDocParser.docx(zip(doc("<w:p/>"))));reject(()->FastDocParser.docx(new byte[262145]));reject(()->FastDocParser.docx(new byte[]{1,2,3}));
 reject(()->FastDocParser.read(new ByteArrayInputStream(b(msg)),"application/pdf"));ok(FastDocParser.read(new ByteArrayInputStream(b(msg)),FastDocParser.TEXT).equals(msg));
 System.out.println("PASS "+n+" bounded virtual-document parser checks");
 }
}
