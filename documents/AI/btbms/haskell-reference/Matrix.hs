module OmegaY.Matrix
  ( Matrix (..)
  , emptyMatrix
  , buildMatrix
  , fromColumns
  , toColumns
  , matAt
  , matSet
  , matResizeCols
  , matPushCol
  , matEmpty
  ) where

import Prelude
import Data.IntMap.Strict (IntMap)
import qualified Data.IntMap.Strict as IM

-- 列主序：matData 的键 c 就是第 c 列（对应 C++ 的 data[row + col * nr]）。
-- 不变量：键恰为 [0 .. matCols-1]。行数由 matRows 统一给出，短列在构造时已
-- 补 0，所以 matAt 还要防一手越界。
--
-- 为什么不是 [[Int]]：matSet 原先用 take c ++ [col'] ++ drop (c+1) 改写，
-- 每次写入都复制前缀；展开过程逐列向右推进、且总在最右列写入，于是单次
-- 展开里这条复制链呈二次增长（bms-v4 term=4000：30KB 输出耗 2s、分配 1.6GB）。
-- IntMap 的单点插入是 O(log cols)，把整条曲线拉回线性。
data Matrix = Matrix
  { matRows :: !Int
  , matCols :: !Int
  , matData :: !(IntMap [Int])
  } deriving (Eq, Show)

emptyMatrix :: Matrix
emptyMatrix = Matrix 0 0 IM.empty

buildMatrix :: Int -> Int -> (Int -> Int -> Int) -> Matrix
buildMatrix rows cols f
  | rows <= 0 || cols <= 0 = Matrix (max 0 rows) 0 IM.empty
  | otherwise =
      Matrix rows cols
        (IM.fromDistinctAscList
           [ (c, [ f r c | r <- [0 .. rows - 1] ]) | c <- [0 .. cols - 1] ])

fromColumns :: [[Int]] -> Matrix
fromColumns cols0 =
  let rows = maximum (0 : map length cols0)
      cols = [ take rows (c ++ repeat 0) | c <- cols0 ]
   in Matrix rows (length cols) (IM.fromList (zip [0 ..] cols))

toColumns :: Matrix -> [[Int]]
toColumns = IM.elems . matData

matAt :: Matrix -> Int -> Int -> Int
matAt m r c
  | r < 0 || c < 0 || r >= matRows m || c >= matCols m = 0
  | otherwise =
      case IM.lookup c (matData m) of
        Nothing -> 0
        Just col ->
          let len = length col
           in if r < len then col !! r else 0

matSet :: Matrix -> Int -> Int -> Int -> Matrix
matSet m r c v
  | r < 0 || c < 0 || r >= matRows m || c >= matCols m = m
  | otherwise =
      let col = case IM.lookup c (matData m) of
            Just x -> x
            Nothing -> replicate (matRows m) 0
          col' = take r col ++ [v] ++ drop (r + 1) col
       in m { matData = IM.insert c col' (matData m) }

matResizeCols :: Int -> Matrix -> Matrix
matResizeCols newCols m
  | newCols < 0 = m
  | newCols == matCols m = m
  | otherwise =
      let rows = matRows m
          keep = min newCols (matCols m)
          kept = IM.filterWithKey (\k _ -> k < keep) (matData m)
          pad = IM.fromDistinctAscList
                  [ (k, replicate rows 0) | k <- [keep .. newCols - 1] ]
       in Matrix rows newCols (IM.union kept pad)

matPushCol :: [Int] -> Matrix -> Matrix
matPushCol values m =
  let rows = matRows m
      col = take rows (values ++ repeat 0)
   in Matrix rows (matCols m + 1) (IM.insert (matCols m) col (matData m))

matEmpty :: Matrix -> Bool
matEmpty m = matRows m == 0 || matCols m == 0
