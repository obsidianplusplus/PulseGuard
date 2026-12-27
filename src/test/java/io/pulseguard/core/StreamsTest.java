package io.pulseguard.core;

import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

public class StreamsTest {
    private static final String PLAYER="net/minecraft/world/entity/player/Player",
            SERVER="net/minecraft/server/level/ServerPlayer", METHOD="areEnoughDeepSleeping";
    private static final Handle LAMBDA=new Handle(H_INVOKESTATIC,"java/lang/invoke/LambdaMetafactory","metafactory",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"+
            "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;",false);
    private static final List<Object> tested=new ArrayList<>();
    private static Object firstHit;
    public static boolean check(Object value){tested.add(value);return value==firstHit;}

    private static ClassWriter fixture(String name,String parent){
        ClassWriter c=new ClassWriter(0);
        c.visit(V21,ACC_PUBLIC,name,null,parent,null);
        var init=c.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        init.visitCode();
        init.visitVarInsn(ALOAD,0);
        init.visitMethodInsn(INVOKESPECIAL,parent,"<init>","()V",false);
        init.visitInsn(RETURN);
        init.visitMaxs(1,1);
        init.visitEnd();
        return c;
    }

    private static Class<?> players(EditsTest.Loader loader){
        var p=fixture(PLAYER,"java/lang/Object");
        var m=p.visitMethod(ACC_PUBLIC,"isSleepingLongEnough","()Z",null,null);
        m.visitCode();
        m.visitVarInsn(ALOAD,0);
        m.visitMethodInsn(INVOKESTATIC,Type.getInternalName(StreamsTest.class),"check","(Ljava/lang/Object;)Z",false);
        m.visitInsn(IRETURN);
        m.visitMaxs(1,1);
        m.visitEnd();
        loader.make(p.toByteArray());
        return loader.make(fixture(SERVER,PLAYER).toByteArray());
    }

    private static byte[] sleep(String method,String predicate,boolean parallel){
        var c=fixture(Streams.SLEEP,"java/lang/Object");
        var m=c.visitMethod(ACC_PUBLIC,method,"(ILjava/util/List;)Z",null,null);
        m.visitCode();
        m.visitVarInsn(ALOAD,2);
        m.visitMethodInsn(INVOKEINTERFACE,"java/util/List","stream","()Ljava/util/stream/Stream;",true);
        if(parallel)m.visitMethodInsn(INVOKEINTERFACE,"java/util/stream/Stream","parallel","()Ljava/util/stream/BaseStream;",true);
        if(parallel)m.visitTypeInsn(CHECKCAST,"java/util/stream/Stream");
        m.visitInvokeDynamicInsn("test","()Ljava/util/function/Predicate;",LAMBDA,
                Type.getMethodType("(Ljava/lang/Object;)Z"),new Handle(H_INVOKEVIRTUAL,PLAYER,predicate,"()Z",false),
                Type.getMethodType("(L"+SERVER+";)Z"));
        m.visitMethodInsn(INVOKEINTERFACE,"java/util/stream/Stream","anyMatch","(Ljava/util/function/Predicate;)Z",true);
        m.visitInsn(IRETURN);
        m.visitMaxs(2,3);
        m.visitEnd();
        return c.toByteArray();
    }

    @Test void rejectOtherMethodsPredicatesAndIntermediateOperations() throws Exception {
        assertNull(Edits.patch(Streams.SLEEP,sleep("unrelated","isSleepingLongEnough",false)));
        assertNull(Edits.patch(Streams.SLEEP,sleep(METHOD,"otherPredicate",false)));
        assertNull(Edits.patch(Streams.SLEEP,sleep(METHOD,"isSleepingLongEnough",true)));
    }

    @Test void compareOriginalAndRewrittenInSeparateLoaders() throws Exception {
        var original=sleep(METHOD,"isSleepingLongEnough",false);
        var p=Edits.patch(Streams.SLEEP,original);
        assertNotNull(p);
        assertEquals(List.of("stream "+METHOD+" java/util/stream/Stream.anyMatch"),p.sites());
        assertNull(Edits.patch(Streams.SLEEP,p.bytes()));
        for(byte[] code:new byte[][]{original,p.bytes()}){
            var loader=new EditsTest.Loader();
            var player=players(loader).getConstructor();
            Object a=player.newInstance(),b=player.newInstance(),c=player.newInstance();
            var owner=loader.make(code);
            var status=owner.getConstructor().newInstance();
            var test=owner.getMethod(METHOD,int.class,List.class);
            tested.clear();
            firstHit=b;
            assertEquals(false,test.invoke(status,0,List.of()));
            assertTrue(tested.isEmpty());
            for(List<Object> list:List.of(new ArrayList<>(List.of(a,b,c)),Arrays.asList(a,b,c),List.of(a,b,c))){
                tested.clear();
                assertEquals(true,test.invoke(status,0,list));
                assertEquals(List.of(a,b),tested);
            }
            tested.clear();
            assertEquals(false,test.invoke(status,0,List.of(a,c)));
            assertEquals(List.of(a,c),tested);
            // A custom stream can have behavior different from the list's iterator.
            var custom=new ArrayList<Object>(){
                @Override public Stream<Object> stream(){return Stream.of(b);}
            };
            tested.clear();
            assertEquals(true,test.invoke(status,0,custom));
            assertEquals(List.of(b),tested);
            var failure=assertThrows(InvocationTargetException.class,()->test.invoke(status,0,null));
            assertInstanceOf(NullPointerException.class,failure.getCause());
            var element=assertThrows(InvocationTargetException.class,()->test.invoke(status,0,Arrays.asList(a,null,b)));
            assertInstanceOf(NullPointerException.class,element.getCause());
            firstHit=null;
            tested.clear();
        }
    }
}
