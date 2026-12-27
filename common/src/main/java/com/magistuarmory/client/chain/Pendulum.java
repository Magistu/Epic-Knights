package com.magistuarmory.client.chain;
import org.joml.Vector3d;
import org.joml.Quaterniond;
import static java.lang.Math.*;

// Spherical physical pendulum, in world coordinates and seconds.
final class Pendulum {
 private final Vector3d anchor=new Vector3d(),dir=new Vector3d(),velocity=new Vector3d(),shaft=new Vector3d();
 private double last=Double.NaN;
 private static final double LIMIT=0.91;
 private void constrain(Vector3d pole, Vector3d side){
  double dot=dir.dot(pole);
  if(dot>LIMIT){
   dir.fma(-dot,pole);
   if(dir.lengthSquared()<1e-10)dir.set(side);
   dir.normalize(sqrt(1-LIMIT*LIMIT)).fma(LIMIT,pole);
  }
 }
 Vector3d step(double time,Vector3d point,Vector3d pole,Vector3d side,double length){
  double dt=time-last;
  if(!Double.isFinite(dt)||dt<0||dt>.25||anchor.distanceSquared(point)>9){
   dir.set(0,-1,0);constrain(pole,side);
   velocity.zero();
  }else if(dt>1e-7){
   int count=(int)ceil(dt*240);
   double h=dt/count;
   Vector3d speed=new Vector3d(point).sub(anchor).div(dt);
   if(speed.lengthSquared()>625)speed.normalize(25);
   Vector3d axis=new Vector3d(),prev=new Vector3d(),relative=new Vector3d();
   for(int i=1;i<=count;i++){
    shaft.lerp(pole,i/(double)count,axis);
    if(axis.lengthSquared()<1e-8)axis.set(pole);
    axis.normalize();
    prev.set(dir);
    // Free motion followed by rigid length and handle contact constraints.
    velocity.y-=9.81*h;
    relative.set(velocity).sub(speed).mul(exp(-2.15*h));
    dir.fma(h/length,relative).normalize();
    constrain(axis,side);
    relative.set(dir).sub(prev).mul(length/h);
    relative.fma(-relative.dot(dir),dir);
    if(relative.lengthSquared()>144)relative.normalize(12);
    velocity.set(speed).add(relative);
   }
  }else return new Vector3d(dir);
  last=time;anchor.set(point);shaft.set(pole);
  return new Vector3d(dir);
 }
}
