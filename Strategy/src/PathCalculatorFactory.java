import java.util.HashMap;
import java.util.Map;

public class PathCalculatorFactory {
    private static Map<String ,PathCalculator> pathCalculatorRegistry = new HashMap<>();

    static {
        pathCalculatorRegistry.put("car",new CarPathCalculator());
        pathCalculatorRegistry.put("walk",new WalkPathCalculator());
    }


    public static PathCalculator getPathCalculator(String mode){
        if(pathCalculatorRegistry.containsKey(mode)) return pathCalculatorRegistry.get(mode);

        return (PathCalculator) new RuntimeException("mode not supported");

    }
//    public static PathCalculator getPathCalculator(String mode){
//       if(mode.equals("car")){
//           return new CarPathCalculator();
//       }
//       else if(mode.equals("walk")){
//           return new WalkPathCalculator();
//       }
//       else return null;
//    }
}
