-- Common rules: ignore commas and parentheses in item names.
function name()
  return "common"
end

function text_handler(s)
  s = string.gsub(s, ",", "")
  s = string.gsub(s, "[()]", "")
  return s
end

function input_handler(s)
  return nil
end
