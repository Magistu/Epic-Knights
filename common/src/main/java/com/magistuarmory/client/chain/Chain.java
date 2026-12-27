package com.magistuarmory.client.chain;
import org.joml.Vector3d;
import static java.lang.Math.*;
final class Chain {
 final Vector3d[][] p,old;
 final int count;
 double time=Double.NaN;
 static final double[] gaps={0,2,2,2,4.5};
 Chain(int n){
  count=n;p=new Vector3d[n][5];old=new Vector3d[n][5];
  for(int i=0;i<n;i++)for(int j=0;j<=4;j++){p[i][j]=new Vector3d();old[i][j]=new Vector3d();}
 }
 void step(double now,Vector3d anchor,Vector3d pole,Vector3d side,double unit){
  double dt=now-time;
  var delta=new Vector3d();var root=new Vector3d(p[0][0]);
  var lateral=new Vector3d(pole).cross(side).normalize();
  if(!Double.isFinite(dt)||dt<0||dt>.22||root.distanceSquared(anchor)>9){
   for(int i=0;i<count;i++){
    var dir=new Vector3d(0,-1,0).fma(.05,side);
    if(count==3)dir.fma(.36*sin(i*2*PI/3),lateral).fma(.36*cos(i*2*PI/3),side);
    dir.normalize();p[i][0].set(anchor);
    for(int j=1;j<=4;j++)p[i][j].set(p[i][j-1]).fma(gaps[j]*unit,dir);
   }
   for(int k=0;k<18;k++)project(pole,side,unit,delta);
  }else if(dt>1e-7){
   int steps=(int)ceil(dt*150);double h=dt/steps;
   for(int n=1;n<=steps;n++){
    for(int i=0;i<count;i++){
     root.lerp(anchor,n/(double)steps,p[i][0]);
     for(int j=1;j<=4;j++){
      var x=p[i][j];var v=old[i][j];
      delta.set(v).mul(h);v.set(x);
      x.add(delta);x.y-=9.81*h*h;
     }
    }
    for(int k=0;k<14;k++)project(pole,side,unit,delta);
    for(int i=0;i<count;i++)for(int j=1;j<=4;j++){
     var v=old[i][j];v.sub(p[i][j]).mul(-exp(-2.2*h)/h);
     if(v.lengthSquared()>400)v.normalize(20);
    }
   }
  }else return;
  if(!Double.isFinite(dt)||dt<0||dt>.22||root.distanceSquared(anchor)>9)
   for(int i=0;i<count;i++)for(int j=1;j<=4;j++)old[i][j].zero();
  time=now;
 }
 void project(Vector3d pole,Vector3d side,double unit,Vector3d d){
  for(int i=0;i<count;i++){
   for(int j=1;j<=4;j++){
    var x=p[i][j];var a=p[i][j-1];
    d.set(x).sub(a);double l=d.length();
    if(l<1e-9){x.set(a).fma(unit*gaps[j],side);continue;}
    double weight=j==1?0:j==4?.71:.5;
    d.mul((l-unit*gaps[j])/l);a.fma(weight,d);x.fma(weight-1,d);
    d.set(x).sub(p[i][0]);double s=d.dot(pole);
    if(s>0){
     d.fma(-s,pole);double min=unit*(j==4?3.5:1.05);
     if(d.lengthSquared()<min*min){
      if(d.lengthSquared()<1e-12)d.set(side);
      x.set(p[i][0]).fma(s,pole).add(d.normalize(min));
     }
    }
    for(int k=0;k<i;k++){
     var y=p[k][j];d.set(x).sub(y);
     double sep=unit*(j==4?5.1:.45*j),dist=d.length();
     if(dist<sep&&dist>1e-10){d.mul(.5*(sep-dist)/dist);x.add(d);y.sub(d);}
    }
   }
  }
 }
}
