package br.sentinel.camera;
/** Coarse brightness/activity heuristic, not recognition of aggression. */
final class VigiaActivitySignal {
    static final class Result { final boolean uncertain; final Boolean motion; Result(boolean u,Boolean m){uncertain=u;motion=m;} }
    static Result assess(int[] current,int[] previous,int people){long sum=0;int dark=0;double shift=0;for(int i=0;i<current.length;i++){int c=current[i];sum+=c;if(c<22)dark++;if(previous!=null&&previous.length==current.length)shift+=c-previous[i];}boolean uncertain=(double)sum/current.length<22||(double)dark/current.length>.94;if(uncertain||previous==null||previous.length!=current.length)return new Result(uncertain,null);shift/=current.length;if(Math.abs(shift)>22)return new Result(false,false);int changed=0;for(int i=0;i<current.length;i++)if(Math.abs(current[i]-previous[i]-shift)>28)changed++;double fraction=(double)changed/current.length;return new Result(false,people>=2&&fraction>=.18&&fraction<=.65);}
}
