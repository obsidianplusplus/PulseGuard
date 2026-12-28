package io.pulseguard;

import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static io.pulseguard.RegionSurvey.*;
import static org.junit.jupiter.api.Assertions.*;

class RegionSurveyOrderTest {
    @Test void fragmentedTableGivesForwardOnlyHeaderReads(){
        ReadPlan plan=new ReadPlan();
        int previous=2,backward=0;
        long movement=0;
        for(int i=0;i<1024;i++){
            int start=(i&1)==0?2+i/2:1025-i/2;
            if(start<previous)backward++;
            movement+=Math.abs(start-previous);
            previous=start;
            plan.table.putInt((start<<8)|1);
        }
        assertEquals(511,backward);
        assertEquals(523776,movement);
        plan.table.flip();
        assertTrue(plan.prepare(1026));
        assertEquals(1024,plan.count);
        assertEquals(0,plan.freeSectors);
        for(int i=0;i<plan.count;i++)assertEquals(i+2,plan.locations[i]>>>8);
        assertEquals(1023,(plan.locations[1023]>>>8)-(plan.locations[0]>>>8));
    }

    @Test void intervalPlanAgreesWithSectorBitmapAcrossReuse(){
        ReadPlan plan=new ReadPlan();
        Random random=new Random(7315447);
        int valid=0,invalid=0;
        for(int round=0;round<1000;round++){
            int sectors=round%2==0?(int)(MAX_BYTES/SECTOR):4096;
            int[] entries=new int[1024];
            int end=2;
            for(int i=0;i<1024;i++){
                int span=1+random.nextInt(255);
                if(end+span>sectors)break;
                entries[i]=(end<<8)|span;
                end+=span+random.nextInt(16);
            }
            switch(round%5){
                case 0 -> entries[1023]=entries[0];
                case 1 -> entries[1023]=(sectors<<8)|1;
                case 2 -> entries[1023]=0xffffff01;
                case 3 -> entries[1023]=0x200;
                default -> {}
            }
            plan.table.clear();
            BitSet expected=new BitSet(sectors);
            expected.set(0,2);
            boolean accepted=true;
            int count=0;
            for(int i=entries.length;i>0;i--){
                int swap=random.nextInt(i),value=entries[swap];
                entries[swap]=entries[i-1];
                plan.table.putInt(value);
                if(value==0||!accepted)continue;
                int start=value>>>8,span=value&255,overlap=expected.nextSetBit(start);
                if(start<2||span==0||start+span>sectors||(overlap>=0&&overlap<start+span)){
                    accepted=false;
                }else{
                    count++;
                    expected.set(start,start+span);
                }
            }
            plan.table.flip();
            assertEquals(accepted,plan.prepare(sectors),"case "+round);
            if(accepted){
                valid++;
                assertEquals(count,plan.count);
                assertEquals(sectors-expected.cardinality(),plan.freeSectors);
            }else invalid++;
        }
        assertEquals(200,valid);
        assertEquals(800,invalid);
    }

    @Test void overlapAfterPermutationRejectsContainedIntervalsAndAcceptsAdjacency(){
        ReadPlan plan=new ReadPlan();
        plan.table.putInt(0,(10<<8)|1).putInt(4,(2<<8)|9);
        assertFalse(plan.prepare(16));
        plan.table.clear().putInt(4,(2<<8)|8);
        assertTrue(plan.prepare(16));
        assertEquals(5,plan.freeSectors);
        plan.table.clear().putInt(0,0).putInt(4,0);
        assertTrue(plan.prepare(2));
        assertEquals(0,plan.count);
        assertEquals(0,plan.freeSectors);
    }

    @Test void reportKeepsSpansExternalMarkersAndPerFileRejection(@TempDir Path dir)throws Exception{
        Path region=Files.createDirectories(dir.resolve("region"));
        var bytes=ByteBuffer.allocate(18*SECTOR);
        bytes.putInt(0,(15<<8)|2).putInt(8,(2<<8)|3).putInt(4000,(9<<8)|1);
        bytes.position(15*SECTOR).putInt(2*SECTOR-4).put((byte)4);
        bytes.position(2*SECTOR).putInt(1).put((byte)0x82);
        bytes.position(9*SECTOR).putInt(13).put((byte)2);
        var source=Files.write(region.resolve("r.0.-2.mca"),bytes.array());
        var malformed=ByteBuffer.wrap(bytes.array().clone()).putInt(15*SECTOR,2*SECTOR-3);
        Files.write(region.resolve("r.1.0.mca"),malformed.array());
        Files.write(region.resolve("r.0.0.mca"),new byte[2*SECTOR]);
        var result=scan(dir,"region");
        assertEquals(2,result.files);
        assertEquals(1,result.malformed);
        assertEquals(1,result.skipped);
        assertEquals(3,result.records);
        assertEquals(1,result.external);
        assertEquals(12+2*SECTOR-5,result.payload);
        assertEquals(10,result.freeSectors);
        assertArrayEquals(new int[]{0,0,1,0,1,0},result.codecs);
        assertArrayEquals(bytes.array(),Files.readAllBytes(source));
    }
}
