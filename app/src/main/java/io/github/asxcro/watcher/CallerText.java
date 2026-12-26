package io.github.asxcro.watcher;

final class CallerText {
    static String clean(CharSequence input){
        if(input==null)return "";
        String value=input.toString().replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
        return value.codePointCount(0,value.length())>80?value.substring(0,value.offsetByCodePoints(0,80)):value;
    }
    static String phone(String input){
        String candidate=clean(input).replaceAll("[\\s().-]","");
        return candidate.matches("\\+?[0-9]{3,18}")?candidate:"";
    }
}
