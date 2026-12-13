package tw.local.ailinksync;
import java.security.SecureRandom;
import java.util.Arrays;
final class HandshakeSession {
 interface Transform {byte[] apply(byte[] input);}
 enum State {IDLE,WAIT_CHALLENGE,WAIT_CONFIRM,VERIFIED,FAILED}
 private State state=State.IDLE;private byte[] challenge;private final Transform crypto;
 private boolean confirmed,answered;
 HandshakeSession(Transform crypto){this.crypto=crypto;}
 State state(){return state;}
 byte[] start(){byte[] random=new byte[16];new SecureRandom().nextBytes(random);return start(random);}
 byte[] start(byte[] random){if(random.length!=16)throw new IllegalArgumentException("challenge");challenge=random.clone();confirmed=false;answered=false;state=State.WAIT_CHALLENGE;return A6Frame.handshake(35,challenge);}
 byte[] receive(byte[] frame){if(state!=State.WAIT_CHALLENGE&&state!=State.WAIT_CONFIRM)return null;try{byte[] data=A6Frame.handshakeData(frame);int cmd=frame[2]&255;byte[] response=null;if(cmd==35){byte[] reply=crypto.apply(data.clone());if(reply==null||reply.length!=16)throw new IllegalStateException("crypto");response=A6Frame.handshake(36,reply);answered=true;}else if(cmd==36){if(!Arrays.equals(crypto.apply(challenge.clone()),data)){fail();return null;}confirmed=true;}else throw new IllegalArgumentException("unexpected command");state=confirmed&&answered?State.VERIFIED:answered?State.WAIT_CONFIRM:State.WAIT_CHALLENGE;if(state==State.VERIFIED)challenge=null;return response;}catch(RuntimeException e){fail();throw e;}}
 void fail(){state=State.FAILED;challenge=null;}
}
