package com.yuan.malladmin.export;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.yuan.malladmin.exception.InvalidRequestException;
import static org.junit.jupiter.api.Assertions.*;
class ExportValuesTest {
 @TempDir Path root;
 @Test void filtersAreNormalizedAndImmutable(){var q=new ExportQuery(" 手机 ",BigDecimal.ONE,null);assertEquals("手机",q.keyword());assertEquals(BigDecimal.ONE,q.minPrice());}
 @Test void invertedAndNegativePricesAreRejected(){assertThrows(InvalidRequestException.class,()->new ExportQuery("",BigDecimal.TEN,BigDecimal.ONE));assertThrows(InvalidRequestException.class,()->new ExportQuery("",new BigDecimal("-1"),null));}
 @Test void excessScaleAndKeywordAreRejected(){assertThrows(InvalidRequestException.class,()->new ExportQuery("",new BigDecimal("1.001"),null));assertThrows(InvalidRequestException.class,()->new ExportQuery("a".repeat(101),null,null));}
 @Test void invalidExecutorAndRetentionAreRejected(){assertThrows(IllegalArgumentException.class,()->new ExportSettings(4,2,8,200,100,1024,30,60,3600,3,50,3,root));assertThrows(IllegalArgumentException.class,()->new ExportSettings(1,1,1,2,100,1024,30,60,70,3,50,3,root));}
 @Test void csvQuotesCommaNewlineAndFormula(){assertEquals("\"a,\"\"b\"\"\r\nc\"",ExportFileStore.cell("a,\"b\"\r\nc"));assertEquals("\"'  =1+1\"",ExportFileStore.cell("  =1+1"));assertEquals("\"'\ttext\"",ExportFileStore.cell("\ttext"));assertEquals("\"手机\"",ExportFileStore.cell("手机"));}
 @Test void byteCapChecksBeforeWriting()throws Exception{var bytes=new ByteArrayOutputStream();var out=new ExportWorker.LimitedOutputStream(bytes,3);out.write(new byte[]{1,2,3});assertThrows(java.io.IOException.class,()->out.write(4));assertEquals(3,bytes.size());}
 @Test void artifactNamesCannotEscapeDirectory()throws Exception{var fs=new ExportFileStore(root,1024);assertThrows(IllegalArgumentException.class,()->fs.path("../password"));assertThrows(IllegalArgumentException.class,()->fs.path("job.csv"));}
}
