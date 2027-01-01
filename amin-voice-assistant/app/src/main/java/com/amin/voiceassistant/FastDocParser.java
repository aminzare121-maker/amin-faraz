package com.amin.voiceassistant.owner;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
/** Bounded text extraction from a read-only document selected by the owner. */
final class FastDocParser {
 static final String TEXT="text/plain", DOCX="application/vnd.openxmlformats-officedocument.wordprocessingml.document";
 static byte[] bounded(InputStream in,int max)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[2048];int n;
  while((n=in.read(buf))!=-1){if(n==0)continue;if(out.size()+n>max)throw new IOException("size");out.write(buf,0,n);}return out.toByteArray();
 }
 static String plain(byte[] bytes)throws Exception{if(bytes.length>4096)throw new IOException("size");String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();if(s.startsWith("\uFEFF"))s=s.substring(1);return s.trim();}
 static String docx(byte[] bytes)throws Exception{
  if(bytes.length>262144)throw new IOException("zip size");byte[] main=null;int total=0,entries=0;
  try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(bytes))){for(ZipEntry e;(e=z.getNextEntry())!=null;){if(++entries>64)throw new IOException("entries");byte[] b=bounded(z,Math.min(524288-total,131072));total+=b.length;if("word/document.xml".equals(e.getName())){if(main!=null)throw new IOException("duplicate");main=b;}z.closeEntry();}}
  if(main==null||main.length>65536)throw new IOException("document");String raw=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(main)).toString();
  if(raw.indexOf(0)>=0||raw.toUpperCase(Locale.ROOT).contains("<!DOCTYPE")||raw.toUpperCase(Locale.ROOT).contains("<!ENTITY"))throw new IOException("unsafe xml");
  DocumentBuilderFactory fact=DocumentBuilderFactory.newInstance();fact.setNamespaceAware(true);fact.setExpandEntityReferences(false);
  DocumentBuilder builder=fact.newDocumentBuilder();builder.setEntityResolver((publicId,systemId)->{throw new org.xml.sax.SAXException("external entity");});
  Document doc=builder.parse(new ByteArrayInputStream(main));String w="http://schemas.openxmlformats.org/wordprocessingml/2006/main";
  NodeList ps=doc.getElementsByTagNameNS(w,"p");String result=null;
  for(int i=0;i<ps.getLength();i++){Element p=(Element)ps.item(i);NodeList ts=p.getElementsByTagNameNS(w,"t");StringBuilder b=new StringBuilder();for(int j=0;j<ts.getLength();j++){b.append(ts.item(j).getTextContent());if(b.length()>4096)throw new IOException("text");}String s=b.toString().trim();if(!s.isEmpty()){if(result!=null)throw new IOException("multiple paragraphs");result=s;}}
  if(result==null)throw new IOException("empty");return result;
 }
 static String read(InputStream in,String mime)throws Exception{if(TEXT.equals(mime))return plain(bounded(in,4096));if(DOCX.equals(mime))return docx(bounded(in,262144));throw new IOException("unsupported");}
}
